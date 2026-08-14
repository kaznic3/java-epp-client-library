package kz.newt.eppclient;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface Evidence {
    Level level();
    String source();
    String section();
    String capturedOrReviewed();
    String[] redactions() default {};

    enum Level { UNIT_BOUNDARY, NORMATIVE, LOCAL_TRANSPORT, SERVER_CAPTURED, LIVE_KAZNIC }
}
