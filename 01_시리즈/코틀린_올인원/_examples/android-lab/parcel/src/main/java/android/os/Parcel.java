package android.os;

import java.util.ArrayList;
import java.util.List;

/** 넣은 차례대로 꺼내는 상자. 이름표는 없다. */
public final class Parcel {
    public final List<Object> values = new ArrayList<>();
    private int next = 0;

    public void rewind() { next = 0; }

    public void writeString(String value) { values.add(value); }
    public void writeInt(int value) { values.add(value); }
    public void writeLong(long value) { values.add(value); }

    public String readString() { return (String) values.get(next++); }
    public int readInt() { return (int) values.get(next++); }
    public long readLong() { return (long) values.get(next++); }
}
