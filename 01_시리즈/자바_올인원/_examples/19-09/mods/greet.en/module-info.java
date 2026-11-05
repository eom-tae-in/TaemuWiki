module greet.en {
    requires greet.api;
    provides api.Greeter with en.HelloEn;
}
