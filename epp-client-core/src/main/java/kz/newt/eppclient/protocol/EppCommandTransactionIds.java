package kz.newt.eppclient.protocol;

import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import kz.newt.eppclient.command.EppCommand;

/**
 * Keeps a client transaction ID stable for the lifetime of one command object. Identity-based weak
 * keys avoid both value-based record equality and retaining commands after previews/execution are
 * complete.
 */
public final class EppCommandTransactionIds {
    private static final ReferenceQueue<EppCommand<?>> STALE_COMMANDS = new ReferenceQueue<>();
    private static final Map<IdentityWeakReference, String> IDS = new HashMap<>();

    private EppCommandTransactionIds() {}

    /** Префикс clTRID виден оператору в журнале реестра, поэтому он повторяет имя операции. */
    public static synchronized String id(EppCommand<?> command) {
        expungeStaleEntries();
        IdentityWeakReference lookup = new IdentityWeakReference(command, null);
        String existing = IDS.get(lookup);
        if (existing != null) return existing;

        String created = next(command.operation().replace(':', '-').toUpperCase(Locale.ROOT));
        IDS.put(new IdentityWeakReference(command, STALE_COMMANDS), created);
        return created;
    }

    /** Идентификатор для кадров сессии: у них нет объекта команды, за который можно зацепиться. */
    public static String next(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    private static void expungeStaleEntries() {
        IdentityWeakReference stale;
        while ((stale = (IdentityWeakReference) STALE_COMMANDS.poll()) != null) {
            IDS.remove(stale);
        }
    }

    private static final class IdentityWeakReference extends WeakReference<EppCommand<?>> {
        private final int identityHash;

        private IdentityWeakReference(EppCommand<?> referent, ReferenceQueue<EppCommand<?>> queue) {
            super(referent, queue);
            identityHash = System.identityHashCode(referent);
        }

        @Override
        public int hashCode() {
            return identityHash;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof IdentityWeakReference reference)) return false;
            EppCommand<?> command = get();
            return command != null && command == reference.get();
        }
    }
}
