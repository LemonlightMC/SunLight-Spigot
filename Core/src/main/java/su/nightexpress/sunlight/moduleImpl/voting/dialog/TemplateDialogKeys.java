package su.nightexpress.sunlight.moduleImpl.voting.dialog;

import su.nightexpress.nightcore.ui.dialog.wrap.DialogKey;
import su.nightexpress.sunlight.moduleImpl.voting.model.TemplateDraft;

public class TemplateDialogKeys {

    public static final DialogKey<TemplateDraft> TEMPLATE_CREATE      = new DialogKey<>("voting_template_create");
    public static final DialogKey<TemplateDraft> TEMPLATE_ID          = new DialogKey<>("voting_template_id");
    public static final DialogKey<TemplateDraft> TEMPLATE_DISPLAY     = new DialogKey<>("voting_template_display");
    public static final DialogKey<TemplateDraft> TEMPLATE_DESCRIPTION = new DialogKey<>("voting_template_description");
    public static final DialogKey<TemplateDraft> TEMPLATE_DURATION    = new DialogKey<>("voting_template_duration");
    public static final DialogKey<TemplateDraft> TEMPLATE_OPTION      = new DialogKey<>("voting_template_option");

    private TemplateDialogKeys() {
    }
}
