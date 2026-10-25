package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.renderers.MobFormRenderer;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIModelPoseEditor;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UITextareaOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class UIMobFormPanel extends UIFormPanel<MobForm>
{
    private static List<String> mobIDs;

    public UIModelPoseEditor poseEditor;
    private String poseMobId;
    private String poseMobNBT;
    private boolean poseSlim;

    public UIIcon pickMob;
    public UIIcon pick;
    public UIButton mobNBT;
    public UIToggle slim;

    static
    {
        mobIDs = new ArrayList<>();

        for (ResourceKey<EntityType<?>> key : BuiltInRegistries.ENTITY_TYPE.registryKeySet())
        {
            mobIDs.add(key.identifier().toString());
        }

        mobIDs.sort(Comparator.comparing((a) -> a));
    }

    public static List<String> getMobIDs()
    {
        return mobIDs;
    }

    public UIMobFormPanel(UIForm editor)
    {
        super(editor);

        this.pickMob = new UIIcon(Icons.POSE, (b) ->
        {
            UISearchListContextMenu<String> menu = UISearchListContextMenu.strings(UIKeys.SELECTORS_ENTITY_ID, false, mobIDs, (id) -> this.setValue(this.form.mobID, id));

            menu.set(this.getValue(this.form.mobID));
            this.getContext().replaceContextMenu(menu);
        });
        this.pickMob.tooltip(UIKeys.SELECTORS_ENTITY_ID);
        this.pickMob.h(UIConstants.CONTROL_HEIGHT);
        this.decorateAnimatable(this.pickMob, () -> this.form.mobID);
        this.pick = new UIIcon(Icons.MATERIAL, (b) ->
        {
            Link link = this.getValue(this.form.texture);

            UITexturePicker.open(this.getContext(), link, (l) -> this.setValue(this.form.texture, l));
        });
        this.pick.tooltip(UIKeys.FORMS_EDITOR_MODEL_PICK_TEXTURE);
        this.pick.h(UIConstants.CONTROL_HEIGHT);
        this.decorateAnimatable(this.pick, () -> this.form.texture);
        this.mobNBT = new UIButton(UIKeys.SELECTORS_NBT, (b) -> this.openNBT());
        this.mobNBT.h(UIConstants.CONTROL_HEIGHT);
        this.decorateAnimatable(this.mobNBT, () -> this.form.mobNBT);
        this.slim = new UIToggle(UIKeys.FORMS_EDITOR_SLIM, (b) ->
        {
            this.setValue(this.form.slim, b.getValue());
        });
        this.slim.tooltip(UIKeys.FORMS_EDITOR_SLIM_TOOLTIP);
        this.animate(this.slim, () -> this.form.slim);

        this.poseEditor = new UIModelPoseEditor(this::getFieldBinding);
        this.poseEditor.groups.list.expandUntil(this.poseEditor);

        this.options.add(UI.row(this.pickMob, this.pick, this.mobNBT), this.slim, this.poseEditor);
    }

    private void openNBT()
    {
        UITextareaOverlayPanel panel = new UITextareaOverlayPanel(UIKeys.SELECTORS_NBT, IKey.EMPTY, (nbt) -> this.setValue(this.form.mobNBT, nbt));

        panel.message.removeFromParent();
        panel.text.relative(panel.content).xy(6, 6).w(1F, -12).hTo(panel.bar.area, -6);
        panel.text.wrap();
        panel.text.setText(this.getValue(this.form.mobNBT));
        UIOverlay.addOverlay(this.getContext(), panel, 0.5F, 0.6F);
    }

    @Override
    public void startEdit(MobForm form)
    {
        super.startEdit(form);

        this.refreshPose();
    }

    private void refreshPose()
    {
        this.poseMobId = this.getValue(this.form.mobID);
        this.poseMobNBT = this.getValue(this.form.mobNBT);
        this.poseSlim = this.getValue(this.form.slim);
        this.poseEditor.setPoseTree(this.form.pose);
        this.poseEditor.setPose(this.form.pose.buildStaticPose(), this.poseMobId);
        this.poseEditor.fillGroups(MobFormRenderer.getRig(this.form), null, true, null);
        this.options.resize();
    }

    @Override
    public void render(UIContext context)
    {
        if (this.form != null && (!this.getValue(this.form.mobID).equals(this.poseMobId) || !this.getValue(this.form.mobNBT).equals(this.poseMobNBT) || this.getValue(this.form.slim) != this.poseSlim))
        {
            this.refreshPose();
        }

        super.render(context);
    }

    @Override
    public void pickBone(String bone, boolean additive)
    {
        super.pickBone(bone, additive);
        this.poseEditor.selectBone(bone, additive);
    }
}
