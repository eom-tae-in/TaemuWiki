package demo;

import org.slf4j.*;

// 로거 나무와 additivity, 어펜더 문턱: conf/tree.xml
public class Tree {
    public static void main(String[] a) {
        LoggerFactory.getLogger("com.shop.order").info("① com.shop 어펜더 + 루트 어펜더");
        LoggerFactory.getLogger("com.shop.order").debug("② com.shop은 DEBUG, 루트 어펜더의 문턱은 INFO");
        LoggerFactory.getLogger("com.pay.card").info("③ com.pay는 additivity=false");
    }
}
