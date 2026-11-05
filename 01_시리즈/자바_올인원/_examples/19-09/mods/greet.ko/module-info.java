module greet.ko {
    requires greet.api;
    provides api.Greeter with ko.HelloKo;      // ko 패키지는 exports하지 않아요
}
