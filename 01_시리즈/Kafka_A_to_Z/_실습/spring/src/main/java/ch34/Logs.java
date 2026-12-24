package ch34;

import ch.qos.logback.classic.*;
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.*;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.slf4j.LoggerFactory;

/** 화면에 나갈 로그를 화면 대신 메모리에 모아서, 크기와 내용을 봐요. */
final class Logs implements AutoCloseable {
    final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final OutputStreamAppender<ILoggingEvent> to = new OutputStreamAppender<>();
    private final Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);

    private final List<Appender<ILoggingEvent>> screen = new ArrayList<>();
    private final Level before = root.getLevel();

    /** 스프링 앱이 켜지며 로그 설정을 다시 하니, 앱을 켠 뒤에 불러요. */
    Logs() {
        var line = new PatternLayoutEncoder(); line.setContext(root.getLoggerContext()); line.setPattern("%d %p %c{0} - %m%n"); line.start();
        to.setContext(root.getLoggerContext()); to.setEncoder(line); to.setOutputStream(bytes); to.start();
        root.iteratorForAppenders().forEachRemaining(screen::add); root.addAppender(to);
        screen.forEach(root::detachAppender); root.setLevel(Level.WARN);
    }
    String text() { return bytes.toString(StandardCharsets.UTF_8); }
    @Override public void close() { root.setLevel(before); screen.forEach(root::addAppender); root.detachAppender(to); to.stop(); }
}
