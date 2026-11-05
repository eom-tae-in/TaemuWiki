@FunctionalInterface
interface F2_ObjectMethod { int compare(String x, String y); boolean equals(Object o); String toString(); }
class UseF2 { F2_ObjectMethod f = (x, y) -> x.length() - y.length(); }
