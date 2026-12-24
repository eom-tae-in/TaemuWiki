class FallThrough {
    static int status(String error) {
        int code = 500;
        switch (error) {
            case "KEY_REUSED": code = 409;                   // break가 빠졌어요
            case "FORBIDDEN": code = 403;
        }
        return code;
    }
}
