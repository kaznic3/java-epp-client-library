package kz.nic.epp.core;

import java.util.Collection;

public interface CommandProvider {
    Collection<? extends EppCommand> commands();
}
