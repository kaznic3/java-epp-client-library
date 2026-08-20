package kz.newt.eppclient.command;

import java.util.Objects;
import kz.newt.eppclient.EppSpecification;

/**
 * Общее состояние всех builder-ов команд: версию спецификации задаёт фабрика, а не подкласс
 * команды. Раньше каждая команда объявляла собственный {@code specification()} с захардкоженной
 * константой; теперь константа живёт в одном месте — в {@link kz.newt.eppclient.EppCommandFactory}.
 *
 * @param <B> собственный тип builder-а, чтобы цепочки вызовов возвращали конкретный тип
 */
public abstract class EppCommandBuilder<B extends EppCommandBuilder<B>> {
    private final EppSpecification specification;

    protected EppCommandBuilder(EppSpecification specification) {
        this.specification = Objects.requireNonNull(specification, "specification");
    }

    public final EppSpecification specification() {
        return specification;
    }

    @SuppressWarnings("unchecked")
    protected final B self() {
        return (B) this;
    }
}
