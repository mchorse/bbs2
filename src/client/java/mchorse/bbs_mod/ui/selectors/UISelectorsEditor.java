package mchorse.bbs_mod.ui.selectors;

import com.mojang.brigadier.StringReader;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.selectors.EntitySelector;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.UIFormPalette;
import mchorse.bbs_mod.ui.forms.UINestedEdit;
import mchorse.bbs_mod.ui.forms.editors.panels.UIMobFormPanel;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.context.UISimpleBarContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextarea;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.input.text.utils.TextLine;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIStringOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.context.UICrudContextMenu;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.util.Identifier;

import java.util.List;

public class UISelectorsEditor extends UIElement
{
    public UISelectorList selectors;

    public UIElement column;
    public UIToggle enabled;
    public UINestedEdit form;
    public UIButton entity;
    public UITextbox name;
    public UITextarea<TextLine> nbt;

    private EntitySelector current;

    public UISelectorsEditor()
    {
        this.selectors = new UISelectorList((l) -> this.setSelector(l.get(0), false));
        this.selectors.setList(BBSModClient.getSelectors().selectors);
        this.selectors.update();
        this.selectors.h(120);

        this.enabled = new UIToggle(UIKeys.CAMERA_PANELS_ENABLED, (b) ->
        {
            this.current.enabled = b.getValue();

            BBSModClient.getSelectors().update();
        });

        this.form = new UINestedEdit((editing) ->
        {
            UIFormPalette.open(this.getParent(UIOverlay.class), editing, this.current.form, true, (form) ->
            {
                this.current.form = FormUtils.copy(form);

                this.form.setForm(this.current.form);
                BBSModClient.getSelectors().update();
            });
        });
        this.entity = new UIButton(UIKeys.GENERAL_PICK, (b) ->
        {
            UIStringOverlayPanel panel = new UIStringOverlayPanel(UIKeys.SELECTORS_ENTITY_ID, UIMobFormPanel.getMobIDs(), (id) ->
            {
                try
                {
                    this.current.entity = id.isEmpty() ? null : Identifier.of(id);
                }
                catch (Exception e)
                {
                    this.current.entity = null;
                }

                this.updateEntityLabel();

                BBSModClient.getSelectors().update();
            });

            panel.set(this.current.entity == null ? "" : this.current.entity.toString());
            UIOverlay.addOverlay(this.getContext(), panel);
        });
        this.name = new UITextbox(100, (t) ->
        {
            this.current.name = t;

            BBSModClient.getSelectors().update();
        });
        this.nbt = new UITextarea<>((t) ->
        {
            try
            {
                if (t.trim().isEmpty())
                {
                    this.current.nbt = null;
                }
                else
                {
                    this.current.nbt = (new StringNbtReader(new StringReader(t))).parseCompound();
                }

                BBSModClient.getSelectors().update();
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }
        });

        this.nbt.background().wrap().h(80);

        this.selectors.context((menu) ->
        {
            UISimpleBarContextMenu bar = new UISimpleBarContextMenu();
            UICrudContextMenu crud = UICrudContextMenu.attach(bar)
                .add(UIKeys.SELECTORS_CONTEXT_ADD, () ->
                {
                    EntitySelector element = new EntitySelector();

                    this.selectors.add(element);
                    this.setSelector(element, true);
                    BBSModClient.getSelectors().update();
                });

            if (this.current != null)
            {
                crud.remove(UIKeys.SELECTORS_CONTEXT_REMOVE, () ->
                {
                    List<EntitySelector> list = this.selectors.getList();

                    list.remove(this.current);
                    this.setSelector(list.isEmpty() ? null : list.get(0), true);
                    BBSModClient.getSelectors().update();
                });
            }

            menu.custom(bar);
        });

        this.column = UI.column(UIConstants.MARGIN, 0,
            this.enabled,
            this.form,
            UI.label(UIKeys.SELECTORS_ENTITY_ID).marginTop(UIConstants.SECTION_GAP),
            this.entity,
            UI.label(UIKeys.SELECTORS_NAME_TAG).marginTop(UIConstants.SECTION_GAP),
            this.name,
            UI.label(UIKeys.SELECTORS_NBT).marginTop(UIConstants.SECTION_GAP),
            this.nbt
        );

        this.column(UIConstants.MARGIN).vertical().stretch();
        this.add(this.selectors, this.column);

        this.setSelector(this.selectors.getList().isEmpty() ? null : this.selectors.getList().get(0), true);
    }

    private void setSelector(EntitySelector selector, boolean select)
    {
        this.current = selector;

        /* The properties column is detached entirely when there is nothing to
         * edit, since column layouts still reserve space for invisible children */
        if (selector == null)
        {
            this.column.removeFromParent();
        }
        else
        {
            if (!this.getChildren().contains(this.column))
            {
                this.add(this.column);
            }

            this.enabled.setValue(selector.enabled);
            this.form.setForm(selector.form);
            this.updateEntityLabel();
            this.name.setText(selector.name);
            this.nbt.setText(selector.nbt == null ? "" : selector.nbt.toString());
        }

        if (select)
        {
            this.selectors.setCurrentScroll(selector);
        }

        UIElement parent = this.getParent();

        if (parent != null)
        {
            parent.resize();
        }
    }

    private void updateEntityLabel()
    {
        this.entity.label = this.current == null || this.current.entity == null
            ? UIKeys.GENERAL_PICK
            : IKey.constant(this.current.entity.toString());
    }
}
