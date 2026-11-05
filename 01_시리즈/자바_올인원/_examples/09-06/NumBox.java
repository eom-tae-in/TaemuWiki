/** 바운드가 있으면 첫 번째 바운드로 소거 */
public class NumBox<T extends Number> {
    private T value;
    public T get() { return value; }
    public double twice() { return value.doubleValue() * 2; }
}
