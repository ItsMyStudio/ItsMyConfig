package to.itsme.itsmyconfig.processor.console;

import net.kyori.adventure.text.Component;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.filter.AbstractFilter;
import org.apache.logging.log4j.message.Message;
import org.apache.logging.log4j.message.SimpleMessage;
import to.itsme.itsmyconfig.message.AudienceResolver;
import to.itsme.itsmyconfig.util.Strings;
import to.itsme.itsmyconfig.util.Utilities;

import java.util.Optional;

public class Log4JFilter extends AbstractFilter implements ConsoleFilter {

    @Override
    public void hook() {
        final LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
        final var config = ctx.getConfiguration();
        config.getLoggerConfig(LogManager.ROOT_LOGGER_NAME).addFilter(this);
        ctx.updateLoggers();
    }

    @Override
    public void unhook() {
        final LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
        final var config = ctx.getConfiguration();
        config.getLoggerConfig(LogManager.ROOT_LOGGER_NAME).removeFilter(this);
        ctx.updateLoggers();
    }

    @Override
    public Result filter(LogEvent event) {
        return checkMessage(event.getMessage());
    }

    @Override
    public Result filter(Logger logger, Level level, Marker marker, Message msg, Throwable t) {
        return checkMessage(msg);
    }

    @Override
    public Result filter(Logger logger, Level level, Marker marker, Object msg, Throwable t) {
        if (msg instanceof String) {
            return checkMessage(new SimpleMessage((String) msg));
        }
        return Result.NEUTRAL;
    }

    @Override
    public Result filter(Logger logger, Level level, Marker marker, String msg, Object... params) {
        return checkMessage(new SimpleMessage(msg));
    }

    private Result checkMessage(Message message) {
        if (message == null) {
            return Result.NEUTRAL;
        }

        String content = message.getFormattedMessage();
        Optional<String> parsed = Strings.parsePrefixedMessage(content);

        if (parsed.isPresent()) {
            try {
                // Translate the parsed message (which has the prefix removed)
                Component translated = Utilities.translate(parsed.get());

                // Console output is flattened to legacy text, so gradients are not preserved there.
                AudienceResolver.resolve(org.bukkit.Bukkit.getConsoleSender()).sendMessage(translated);

                // Deny the original message to prevent it from being logged in its raw form
                return Result.DENY;
            } catch (Exception ignored) {
            }
        }

        return Result.NEUTRAL;
    }

}
