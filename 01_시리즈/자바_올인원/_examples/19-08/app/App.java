package app;

import java.io.*;

/** 에이전트의 대상 앱. 인자 wait이면 pid를 찍고 표준 입력의 한 줄을 기다렸다가 한 번 더 주문해요. */
public class App {
    public static void main(String[] args) throws IOException {
        Shop shop = new Shop();
        System.out.println("[app] 1차 주문: " + shop.order("책", 2));
        if (args.length > 0 && args[0].equals("wait")) {
            System.out.println("[app] pid " + ProcessHandle.current().pid() + " · 에이전트를 기다려요");
            new BufferedReader(new InputStreamReader(System.in)).readLine();
            System.out.println("[app] 2차 주문: " + shop.order("펜", 3));
        }
    }
}
