import java.util.*;
// O2: Optional 반환 메서드를 map에 넣으면 Optional<Optional<…>>
class O2 {
    record Address(String city) {}
    record User(String name, Address address) {}
    Optional<Address> addressOf(User u) { return Optional.ofNullable(u.address()); }
    Optional<Address> f(Optional<User> user) {
        return user.map(this::addressOf);
    }
}
