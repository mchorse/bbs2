package mchorse.bbs_mod.ui.utils.pose;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.animation.ActionConfig;
import mchorse.bbs_mod.cubic.animation.ActionsConfig;
import mchorse.bbs_mod.cubic.animation.IAnimator;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.values.ValueActionsConfig;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.forms.editors.IFormFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.list.UISearchList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;

import java.util.Collection;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIActionsConfigEditor extends UIElement
{
    public UIStringList actions;
    public UISearchList<String> animations;
    public UIToggle loop;
    public UITrackpad speed;
    public UITrackpad fade;
    public UITrackpad tick;

    private final Supplier<IFormFieldBinding> binding;
    private final Supplier<ValueActionsConfig> property;
    private final ICursor cursor;
    private final Runnable afterEdit;

    public UIActionsConfigEditor(Supplier<IFormFieldBinding> binding, Supplier<ValueActionsConfig> property, Runnable afterEdit)
    {
        this.binding = binding;
        this.property = property;
        this.cursor = IFormFieldBinding.cursorOf(binding);
        this.afterEdit = afterEdit;

        this.actions = new UIStringList((l) -> this.pickAction(l.get(0), false));
        this.actions.scroll.cancelScrolling();
        this.actions.background().h(112);

        this.animations = new UISearchList<>(new UIStringList((l) ->
        {
            this.edit((config) -> config.name = this.animations.list.getIndex() == 0 ? "" : l.get(0));
        }));
        this.animations.list.cancelScrolling();
        this.animations.label(UIKeys.GENERAL_SEARCH).list.background();
        this.animations.h(112);
        this.loop = new UIToggle(UIKeys.FORMS_EDITORS_ACTIONS_LOOPS, (b) -> this.edit((config) -> config.loop = b.getValue()));
        this.speed = new UITrackpad((v) -> this.edit((config) -> config.speed = v.floatValue()));
        this.fade = new UITrackpad((v) -> this.edit((config) -> config.fade = v.floatValue()));
        this.fade.limit(0);
        this.tick = new UITrackpad((v) -> this.edit((config) -> config.tick = v.intValue()));
        this.tick.limit(0).integer();

        this.decorate(this.actions);
        this.decorate(this.animations);
        this.decorate(this.animations.search);
        IFormFieldBinding.accent(this.animations.list, this.binding, this.property);
        this.decorate(this.loop);
        this.decorate(this.speed);
        this.decorate(this.fade);
        this.decorate(this.tick);
        UIFieldBinding.insertTrackKey(this, this.cursor, this.whenBound(), this::addTrack);
        this.loop.add(new UIRenderable((context) -> this.refreshFromBinding()));

        this.column().vertical().stretch();
        this.add(UI.label(UIKeys.FORMS_EDITORS_MODEL_ACTIONS), this.actions);
        this.add(UI.label(UIKeys.FORMS_EDITORS_ACTIONS_ANIMATIONS).marginTop(UIConstants.SECTION_GAP), this.animations, this.loop);
        this.add(UI.label(UIKeys.FORMS_EDITORS_ACTIONS_SPEED).marginTop(UIConstants.SECTION_GAP), this.speed);
        this.add(UI.label(UIKeys.FORMS_EDITORS_ACTIONS_FADE).marginTop(UIConstants.SECTION_GAP), this.fade);
        this.add(UI.label(UIKeys.FORMS_EDITORS_ACTIONS_TICK).marginTop(UIConstants.SECTION_GAP), this.tick);
    }

    public void setConfigs(ModelForm form)
    {
        ModelFormRenderer renderer = (ModelFormRenderer) FormUtilsClient.getRenderer(form);
        ModelInstance model = renderer.getModel();

        renderer.ensureAnimator(0F);

        IAnimator animator = renderer.getAnimator();
        Collection<String> animationNames = model != null ? model.animations.animations.keySet() : null;
        Collection<String> actionNames = animator != null ? animator.getActions() : null;

        this.animations.list.clear();
        this.actions.clear();

        if (animationNames != null)
        {
            this.animations.list.add(animationNames);
            this.animations.list.sort();
            this.animations.list.getList().add(0, UIKeys.GENERAL_NONE.get());
            this.animations.list.update();
        }

        if (actionNames != null)
        {
            this.actions.add(actionNames);
            this.actions.sort();
            this.pickAction("idle", true);
        }
    }

    private void pickAction(String key, boolean select)
    {
        if (select)
        {
            this.actions.setCurrentScroll(key);
        }

        this.fillFields();
    }

    private void fillFields()
    {
        ActionConfig config = this.displayAction();

        this.animations.list.setCurrentScroll(config.name);

        if (this.animations.list.getIndex() == -1)
        {
            this.animations.list.setIndex(0);
        }

        this.loop.setValue(config.loop);
        this.speed.setValue(config.speed);
        this.fade.setValue(config.fade);
        this.tick.setValue(config.tick);
    }

    private void refreshFromBinding()
    {
        if (this.binding.get() == null)
        {
            return;
        }

        if (!this.speed.isDragging() && !this.speed.textbox.isFocused())
        {
            this.speed.setValue(this.displayAction().speed);
        }

        if (!this.fade.isDragging() && !this.fade.textbox.isFocused())
        {
            this.fade.setValue(this.displayAction().fade);
        }

        if (!this.tick.isDragging() && !this.tick.textbox.isFocused())
        {
            this.tick.setValue(this.displayAction().tick);
        }

        if (!this.animations.search.textbox.isFocused())
        {
            ActionConfig config = this.displayAction();

            this.loop.setValue(config.loop);
            this.animations.list.setCurrent(config.name);

            if (this.animations.list.getIndex() == -1)
            {
                this.animations.list.setIndex(0);
            }
        }
    }

    private void edit(Consumer<ActionConfig> mutator)
    {
        ValueActionsConfig property = this.property.get();

        if (property == null)
        {
            return;
        }

        String key = this.selectedKey();
        IFormFieldBinding resolved = this.binding.get();
        Consumer<ActionsConfig> wrap = (configs) ->
        {
            ActionConfig config = configs.actions.get(key);

            if (config == null)
            {
                config = new ActionConfig(key);
                configs.actions.put(key, config);
            }

            mutator.accept(config);
        };

        if (resolved != null)
        {
            resolved.edit(property, wrap);
        }
        else
        {
            BaseValue.edit(property, (p) -> wrap.accept(p.getOriginalValue()));
        }

        if (this.afterEdit != null)
        {
            this.afterEdit.run();
        }
    }

    private ActionsConfig displayConfigs()
    {
        ValueActionsConfig property = this.property.get();

        if (property == null)
        {
            return null;
        }

        IFormFieldBinding resolved = this.binding.get();

        return resolved != null ? resolved.displayTarget(property) : property.getOriginalValue();
    }

    private ActionConfig displayAction()
    {
        ActionsConfig configs = this.displayConfigs();
        String key = this.selectedKey();

        return configs == null ? new ActionConfig(key) : configs.getConfig(key);
    }

    private String selectedKey()
    {
        String key = this.actions.getCurrentFirst();

        return key == null ? "" : key;
    }

    private void decorate(UIElement field)
    {
        field.context((menu) ->
        {
            IFormFieldBinding resolved = this.binding.get();
            ValueActionsConfig property = this.property.get();

            if (resolved != null && property != null)
            {
                resolved.menu(menu, property);
            }
        });
        IFormFieldBinding.accent(field, this.binding, this.property);
        UIFieldBinding.insertTrackKey(field, this.cursor, this.whenBound(), this::addTrack);
    }

    private Supplier<ValueActionsConfig> whenBound()
    {
        return () -> this.binding.get() == null ? null : this.property.get();
    }

    private void addTrack(BaseKeyframeFactoryValue<?> property)
    {
        IFormFieldBinding resolved = this.binding.get();

        if (resolved != null)
        {
            resolved.addTrack(property);
        }
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        data.putString("action", this.actions.getCurrentFirst());
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        this.pickAction(data.getString("action"), true);
    }
}
