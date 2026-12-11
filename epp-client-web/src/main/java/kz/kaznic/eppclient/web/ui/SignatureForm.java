package kz.kaznic.eppclient.web.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.server.streams.UploadHandler;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import kz.kaznic.eppclient.profile.v1.DetachedSignature;
import kz.kaznic.eppclient.profile.v1.DigitalSignature;

/**
 * Owns the signer selection and the current CMS: either one in-memory upload or a signature made in
 * NCALayer. Every source change bumps a version, so a late result of a replaced source is dropped.
 */
final class SignatureForm extends VerticalLayout {
    private static final String SIGNATURE_PROMPT = "CMS-файл: DER, PEM или Base64; размер до 1 МиБ";

    private final Runnable onChange;
    private final BooleanSupplier active;
    private final Select<DigitalSignature.SignerRole> signatureSigner = new Select<>();
    private final Button ncaLayer = new Button("Подписать в NCALayer", VaadinIcon.KEY.create());
    private final Upload signatureUpload = createSignatureUpload();
    private final Span signatureInfo = Ui.secondary(new Span(SIGNATURE_PROMPT));

    private Runnable onNcaLayer = () -> {};
    private String signatureCms = "";
    private volatile long signatureUploadVersion;
    private volatile String signatureUploadName;
    private volatile long signatureUploadSize = -1;

    SignatureForm(Runnable onChange, BooleanSupplier active) {
        this.onChange = onChange;
        this.active = active;
        setPadding(false);
        setSpacing(false);
        addClassName("epp-signature-form");
        setWidthFull();
        signatureSigner.setLabel("Роль подписанта");
        signatureSigner.setItems(DigitalSignature.SignerRole.values());
        signatureSigner.setItemLabelGenerator(CommandCatalog::describe);
        signatureSigner.setRenderer(
                Ui.twoLines(CommandCatalog::describe, DigitalSignature.SignerRole::wire));
        signatureSigner.setValue(DigitalSignature.SignerRole.CURRENT_REGISTRANT);
        signatureSigner.addValueChangeListener(event -> changed());
        signatureUpload.setMaxFiles(1);
        signatureUpload.setMaxFileSize(DetachedSignature.MAX_FILE_BYTES);
        signatureUpload.setWidthFull();
        signatureUpload.addStartedListener(
                event -> {
                    signatureUploadVersion++;
                    signatureUploadName = event.getFileName();
                    signatureUploadSize = event.getContentLength();
                    signatureCms = "";
                    signatureInfo.setText("Проверка CMS-файла…");
                    changed();
                });
        signatureUpload.addFileRejectedListener(
                event -> {
                    forgetSignatureUpload();
                    signatureInfo.setText("Файл отклонён: " + event.getErrorMessage());
                    changed();
                });
        signatureUpload.addFailedListener(
                event -> {
                    forgetSignatureUpload();
                    signatureInfo.setText("Загрузка CMS-файла не завершилась");
                    changed();
                });
        signatureUpload.addFileRemovedListener(
                event -> {
                    forgetSignatureUpload();
                    signatureInfo.setText(SIGNATURE_PROMPT);
                    changed();
                });

        signatureSigner.setWidthFull();
        Ui.requirement(signatureSigner, true);
        ncaLayer.addThemeVariants(ButtonVariant.PRIMARY);
        ncaLayer.setTooltipText(
                "Документ формируется из данных реестра; регистрант выбирает ключ НУЦ РК и вводит пароль в окне NCALayer");
        ncaLayer.addClickListener(event -> onNcaLayer.run());
        Span marker = new Span("*");
        marker.addClassName("required-marker");
        Span uploadLabel = new Span(new Span("CMS-файл"), marker);
        signatureUpload.getElement().setAttribute("aria-label", "CMS-файл, обязательное поле");
        FormLayout fields = Ui.form();
        fields.add(Ui.section("Подпись"), 2);
        fields.add(signatureSigner, 2);
        fields.add(uploadLabel, 2);
        fields.add(ncaLayer, 2);
        fields.add(Ui.secondary(new Span("или готовый CMS-файл:")), 2);
        fields.add(signatureUpload, 2);
        fields.add(signatureInfo, 2);
        add(fields);
    }

    /** Registers the action behind «Подписать в NCALayer». */
    void onNcaLayer(Runnable action) {
        onNcaLayer = action;
    }

    /**
     * Drops the current CMS before a signature is made outside the upload and shows {@code text}.
     *
     * @return version that {@link #acceptExternal} and {@link #failExternal} must present
     */
    long beginExternal(String text) {
        forgetSignatureUpload();
        if (signatureUpload.isUploading()) signatureUpload.interruptUpload();
        signatureUpload.clearFileList();
        signatureInfo.setText(text);
        changed();
        return signatureUploadVersion;
    }

    /** Shows progress of the signing started with {@code version}, unless it was replaced. */
    void progress(long version, String text) {
        if (version == signatureUploadVersion) signatureInfo.setText(text);
    }

    /**
     * Takes a finished signature unless the source was replaced or the form is no longer active.
     *
     * @return true when the signature became the form's CMS
     */
    boolean acceptExternal(long version, String base64Cms, String description) {
        if (version != signatureUploadVersion || !active.getAsBoolean()) return false;
        String normalized = DetachedSignature.normalizeBase64(base64Cms);
        signatureCms = normalized;
        signatureInfo.setText(
                description + " · SHA-256 " + DetachedSignature.signatureHash(normalized));
        changed();
        return true;
    }

    /** Reports a failed or cancelled signing started with {@code version}. */
    void failExternal(long version, String text) {
        if (version != signatureUploadVersion) return;
        signatureInfo.setText(text);
        changed();
    }

    /** Asks NCALayer in this form's browser window for a detached CMS over {@code document}. */
    CompletableFuture<String> signInNcaLayer(byte[] document, boolean testKeys) {
        return NcaLayer.sign(getElement(), document, testKeys);
    }

    boolean ready() {
        return !signatureCms.isBlank();
    }

    Map<String, String> values() {
        return Map.of(
                "signatureCms",
                signatureCms,
                "signatureSignerRole",
                signatureSigner.getValue().name());
    }

    void clearValues() {
        forgetSignatureUpload();
        if (signatureUpload.isUploading()) signatureUpload.interruptUpload();
        signatureUpload.clearFileList();
        signatureInfo.setText(SIGNATURE_PROMPT);
    }

    private void changed() {
        onChange.run();
    }

    private Upload createSignatureUpload() {
        return new Upload(
                UploadHandler.inMemory(
                        (metadata, bytes) -> {
                            long uploadVersion = signatureUploadVersion;
                            String normalized;
                            try {
                                normalized = DetachedSignature.readBase64(bytes);
                            } catch (IllegalArgumentException exception) {
                                getUI().ifPresent(
                                                ui ->
                                                        ui.access(
                                                                () -> {
                                                                    if (!acceptUpload(
                                                                            uploadVersion,
                                                                            metadata.fileName(),
                                                                            metadata
                                                                                    .contentLength()))
                                                                        return;
                                                                    forgetSignatureUpload();
                                                                    signatureInfo.setText(
                                                                            "CMS отклонён: "
                                                                                    + exception
                                                                                            .getMessage());
                                                                    changed();
                                                                }));
                                return;
                            }
                            // Same value as signatureHash in domain:info after the upload.
                            String sha256 = DetachedSignature.signatureHash(normalized);
                            getUI().ifPresent(
                                            ui ->
                                                    ui.access(
                                                            () -> {
                                                                if (!active.getAsBoolean()
                                                                        || !acceptUpload(
                                                                                uploadVersion,
                                                                                metadata.fileName(),
                                                                                metadata
                                                                                        .contentLength()))
                                                                    return;
                                                                signatureCms = normalized;
                                                                signatureInfo.setText(
                                                                        "CMS: "
                                                                                + metadata
                                                                                        .fileName()
                                                                                + " · SHA-256 "
                                                                                + sha256);
                                                                changed();
                                                            }));
                        }));
    }

    /**
     * Accepts a finished upload unless the file was removed, rejected or replaced meanwhile. Vaadin
     * 25 does not fire the legacy started event for {@link UploadHandler} uploads, so the file name
     * and size are recorded here; when the started event did fire for the same file, its values
     * must match.
     */
    private boolean acceptUpload(long version, String fileName, long fileSize) {
        if (signatureUploadVersion != version) return false;
        if (signatureUploadName != null
                && (!signatureUploadName.equals(fileName)
                        || (signatureUploadSize >= 0
                                && fileSize >= 0
                                && signatureUploadSize != fileSize))) return false;
        signatureUploadName = fileName;
        signatureUploadSize = fileSize;
        return true;
    }

    private void forgetSignatureUpload() {
        signatureUploadVersion++;
        signatureUploadName = null;
        signatureUploadSize = -1;
        signatureCms = "";
    }
}
