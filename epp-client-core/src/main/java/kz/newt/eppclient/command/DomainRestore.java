package kz.newt.eppclient.command;

import static kz.newt.eppclient.command.EppValidation.required;

import java.util.Objects;
import java.util.Set;
import kz.newt.eppclient.EppSpecification;
import kz.newt.eppclient.EppXml;
import kz.newt.eppclient.response.EppResponses;

/** RFC 3915 restore request or follow-up restore report. */
public final class DomainRestore implements EppCommand<EppResponses.RgpRestore> {
    public enum Operation {
        REQUEST("request"),
        REPORT("report");
        private final String value;

        Operation(String value) {
            this.value = value;
        }

        public String value() {
            return value;
        }
    }

    private final EppSpecification specification;
    private final Operation restoreOperation;
    private final String name;
    private final RgpRestoreReport report;

    private DomainRestore(Builder builder) {
        specification = Objects.requireNonNull(builder.specification, "specification");
        restoreOperation = Objects.requireNonNull(builder.operation, "RGP restore operation");
        name = required(builder.name, "domain name");
        report = builder.report;
        if (restoreOperation == Operation.REQUEST && report != null)
            throw new IllegalArgumentException("RGP request must not contain a report");
        if (restoreOperation == Operation.REPORT && report == null)
            throw new IllegalArgumentException("RGP report operation requires a report");
    }

    @Override
    public EppSpecification specification() {
        return specification;
    }

    @Override
    public String operation() {
        return "domain:restore:" + restoreOperation.value();
    }

    @Override
    public Set<String> requiredExtensionUris() {
        return Set.of(EppXml.RGP_EXTENSION_URI);
    }

    public Operation restoreOperation() {
        return restoreOperation;
    }

    public String name() {
        return name;
    }

    public RgpRestoreReport report() {
        return report;
    }

    public static final class Builder {
        private final EppSpecification specification;
        private final Operation operation;
        private String name;
        private RgpRestoreReport report;

        public Builder(EppSpecification specification, Operation operation) {
            this.specification = specification;
            this.operation = operation;
        }

        public Builder name(String value) {
            name = value;
            return this;
        }

        public Builder report(RgpRestoreReport value) {
            report = value;
            return this;
        }

        public DomainRestore build() {
            return new DomainRestore(this);
        }
    }
}
