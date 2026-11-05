package shop;

import mini.Annotations.Component;
import mini.Annotations.Primary;

@Component
@Primary
public class SmsNotifier implements Notifier {
    @Override public String send(String message) { return "sms:" + message; }
}
