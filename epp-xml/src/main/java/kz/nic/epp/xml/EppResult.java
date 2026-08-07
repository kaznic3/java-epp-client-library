package kz.nic.epp.xml;

public record EppResult(int code, String message) {
    public boolean isSuccess() {
        return code >= 1000 && code < 2000;
    }
}
