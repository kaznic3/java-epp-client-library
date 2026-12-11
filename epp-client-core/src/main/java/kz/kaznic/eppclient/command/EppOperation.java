package kz.kaznic.eppclient.command;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Declares the stable wire operation represented by a command class. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface EppOperation {
    /**
     * Names the operation in object:verb form, such as domain:create or session:poll.
     *
     * @return operation identifier
     */
    String value();
}
