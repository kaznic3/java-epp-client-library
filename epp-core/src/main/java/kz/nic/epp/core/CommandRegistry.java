package kz.nic.epp.core;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ServiceLoader;

public final class CommandRegistry {
    private final Map<EppCommandKey, EppCommand> commands = new LinkedHashMap<>();

    public CommandRegistry() {
        this(ServiceLoader.load(CommandProvider.class));
    }

    public CommandRegistry(Iterable<CommandProvider> providers) {
        for (CommandProvider provider : providers) {
            for (EppCommand command : provider.commands()) {
                EppCommand previous = commands.put(command.key(), command);
                if (previous != null) {
                    throw new IllegalStateException("Duplicate EPP command: " + command.key());
                }
            }
        }
    }

    public EppCommand find(EppCommandKey key) {
        return commands.get(key);
    }

    public Map<EppCommandKey, EppCommand> commands() {
        return Map.copyOf(commands);
    }
}
