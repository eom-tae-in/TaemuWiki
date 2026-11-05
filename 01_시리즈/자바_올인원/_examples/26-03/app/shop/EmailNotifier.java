package shop;

import mini.Annotations.Component;

@Component
public class EmailNotifier implements Notifier {
    @Override public String send(String message) { return "email:" + message; }
}
