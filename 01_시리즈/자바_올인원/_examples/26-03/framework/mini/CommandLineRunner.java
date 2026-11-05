package mini;

/** 컨테이너가 다 뜬 뒤 실행할 일. */
public interface CommandLineRunner {
    void run(Container container) throws Exception;
}
