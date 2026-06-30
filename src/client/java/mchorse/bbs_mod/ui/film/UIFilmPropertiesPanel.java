package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.clips.modifiers.TranslateClip;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextarea;
import mchorse.bbs_mod.ui.framework.elements.input.text.utils.TextLine;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import org.joml.Vector3d;

import java.util.function.Consumer;

/**
 * Film property editor — a docked panel that gathers the film-wide tools that
 * used to live in the film options ({@link UIFilmPanel#openFilmMenu}) context
 * menu, grouped into collapsible sections: configuring the recorded player's
 * stats, inserting empty time into every replay, moving the whole scene, and
 * viewing/editing the film's details. It shares a dock cell with the replay
 * properties panel, so the two sit side by side as tabs.
 */
public class UIFilmPropertiesPanel extends UIElement
{
    private final UIFilmPanel filmPanel;
    private Film film;

    public UIElement properties;

    /* Configure player */
    public UITrackpad hp;
    public UITrackpad hunger;
    public UITrackpad xpLevel;
    public UITrackpad xpProgress;
    public UITrackpad mobRecordingRadius;
    public UIButton replaceInventory;
    public UIButton applyToPlayer;

    /* Insert space */
    public UITrackpad insertSpace;
    public UIButton insertSpaceButton;

    /* Move film */
    public UITrackpad moveX;
    public UITrackpad moveY;
    public UITrackpad moveZ;
    public UIButton moveButton;

    /* Details */
    public UILabel nameLabel;
    public UILabel createdLabel;
    public UITextarea<TextLine> description;
    public UILabel statsLabel;
    public UILabel durationLabel;
    public UILabel timeLabel;

    private long lastDetailsUpdate;

    public UIFilmPropertiesPanel(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;

        this.properties = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING,
            this.createPlayerSection(),
            this.createInsertSpaceSection(),
            this.createMoveSection(),
            this.createDetailsSection()
        );

        this.refreshEditPanelOffset();
        this.add(this.properties);
        this.setFilm(null);
    }

    private UISection createPlayerSection()
    {
        this.hp = new UITrackpad((v) -> this.edit((f) -> BaseValue.edit(f.hp, (value) -> value.set(v.floatValue()))));
        this.hp.limit(1, 20, true);

        this.hunger = new UITrackpad((v) -> this.edit((f) -> BaseValue.edit(f.hunger, (value) -> value.set(v.floatValue()))));
        this.hunger.limit(1, 20, true);

        this.xpLevel = new UITrackpad((v) -> this.edit((f) -> BaseValue.edit(f.xpLevel, (value) -> value.set(v.intValue()))));
        this.xpLevel.limit(0).integer();

        this.xpProgress = new UITrackpad((v) -> this.edit((f) -> BaseValue.edit(f.xpProgress, (value) -> value.set(v.floatValue()))));
        this.xpProgress.limit(0, 1).increment(0.01D);

        this.mobRecordingRadius = new UITrackpad((v) -> this.edit((f) -> BaseValue.edit(f.mobRecordingRadius, (value) -> value.set(v.floatValue()))));
        this.mobRecordingRadius.limit(0).integer();
        this.mobRecordingRadius.tooltip(UIKeys.FILM_PLAYER_SETTINGS_MOB_RECORDING_RADIUS_TOOLTIP);

        this.replaceInventory = new UIButton(UIKeys.FILM_REPLACE_INVENTORY, (b) ->
            this.edit((f) -> BaseValue.edit(f.inventory, (inv) -> inv.fromPlayer(MinecraftClient.getInstance().player))));
        this.replaceInventory.w(1F);

        this.applyToPlayer = new UIButton(UIKeys.FILM_APPLY_PLAYER_SETTINGS_TO_PLAYER, (b) ->
            this.edit((f) -> ClientNetwork.sendApplyFilmPlayerSettingsToPlayer(f)));
        this.applyToPlayer.w(1F);

        UISection section = new UISection(UIKeys.FILM_PLAYER_SETTINGS_TITLE);

        section.fields.add(
            UI.label(UIKeys.FILM_PLAYER_SETTINGS_HP), this.hp,
            UI.label(UIKeys.FILM_PLAYER_SETTINGS_HUNGER), this.hunger,
            UI.label(UIKeys.FILM_PLAYER_SETTINGS_XP_LEVEL), this.xpLevel,
            UI.label(UIKeys.FILM_PLAYER_SETTINGS_XP_PROGRESS), this.xpProgress,
            UI.label(UIKeys.FILM_PLAYER_SETTINGS_MOB_RECORDING_RADIUS), this.mobRecordingRadius,
            this.replaceInventory, this.applyToPlayer
        );
        section.rememberAs("film_props_player");

        return section;
    }

    private UISection createInsertSpaceSection()
    {
        this.insertSpace = new UITrackpad();
        this.insertSpace.limit(1).integer().setValue(1D);
        this.insertSpace.tooltip(UIKeys.FILM_INSERT_SPACE_DESCRIPTION);

        this.insertSpaceButton = new UIButton(UIKeys.FILM_INSERT_SPACE_TITLE, (b) -> this.applyInsertSpace());
        this.insertSpaceButton.w(1F);

        UISection section = new UISection(UIKeys.FILM_INSERT_SPACE_TITLE, false);

        section.fields.add(this.insertSpace, this.insertSpaceButton);
        section.rememberAs("film_props_insert_space");

        return section;
    }

    private UISection createMoveSection()
    {
        this.moveX = new UITrackpad();
        this.moveY = new UITrackpad();
        this.moveZ = new UITrackpad();

        UIElement row = UI.row(this.moveX, this.moveY, this.moveZ);

        row.context((menu) ->
        {
            menu.action(Icons.DOWNLOAD, UIKeys.FILM_MOVE_CONTEXT_FILL, () -> this.fillMoveOffset(false));
            menu.action(Icons.DOWNLOAD, UIKeys.FILM_MOVE_CONTEXT_FILL_ROUNDED, () -> this.fillMoveOffset(true));
        });

        this.moveButton = new UIButton(UIKeys.FILM_MOVE_TITLE, (b) -> this.applyMove());
        this.moveButton.w(1F);
        this.moveButton.tooltip(UIKeys.FILM_MOVE_DESCRIPTION);

        UISection section = new UISection(UIKeys.FILM_MOVE_TITLE, false);

        section.fields.add(row, this.moveButton);
        section.rememberAs("film_props_move");

        return section;
    }

    private UISection createDetailsSection()
    {
        this.nameLabel = styleDetailRow(UI.label(IKey.EMPTY));
        this.createdLabel = styleDetailRow(UI.label(IKey.EMPTY));

        UILabel descriptionHeading = UI.label(L10n.lang("bbs.ui.film.details.description")).color(Colors.LIGHTER_GRAY);

        this.description = new UITextarea<>((t) ->
        {
            if (this.film != null)
            {
                this.film.description.set(t);
            }
        });
        this.description.background().wrap(true).padding(8);
        this.description.h(88);

        this.statsLabel = styleDetailRow(UI.label(IKey.EMPTY));
        this.durationLabel = styleDetailRow(UI.label(IKey.EMPTY));
        this.timeLabel = styleDetailRow(UI.label(IKey.EMPTY));

        UISection section = new UISection(L10n.lang("bbs.ui.film.details.button"), false);

        section.fields.add(
            this.nameLabel,
            this.createdLabel,
            descriptionHeading,
            this.description,
            this.statsLabel,
            this.durationLabel,
            this.timeLabel
        );
        section.rememberAs("film_props_details");

        return section;
    }

    /**
     * Reposition the scroll view, leaving room for the panel drag handle when the
     * layout is unlocked — mirrors {@code UIReplayPropertiesPanel}.
     */
    public void refreshEditPanelOffset()
    {
        int top = this.filmPanel.getEditPanelTopOffsetPx();

        this.properties.relative(this).x(0).y(0, top).w(1F).h(1F, -top);
        this.resize();
    }

    public void setFilm(Film film)
    {
        this.film = film;
        this.properties.setVisible(film != null);

        if (film != null)
        {
            this.hp.setValue(film.hp.get());
            this.hunger.setValue(film.hunger.get());
            this.xpLevel.setValue(film.xpLevel.get());
            this.xpProgress.setValue(film.xpProgress.get());
            this.mobRecordingRadius.setValue(film.mobRecordingRadius.get());
            this.description.setText(film.description.get());

            this.updateDetails();
        }

        this.updatePlayerButtons();
    }

    private void edit(Consumer<Film> consumer)
    {
        if (this.film != null)
        {
            consumer.accept(this.film);
        }
    }

    private void applyInsertSpace()
    {
        int amount = (int) this.insertSpace.getValue();

        if (this.film == null || amount <= 0)
        {
            return;
        }

        int cursor = this.filmPanel.getCursor();

        for (Replay replay : this.film.replays.getList())
        {
            for (KeyframeChannel<?> channel : replay.keyframes.getChannels())
            {
                channel.insertSpace(cursor, amount);
            }

            for (KeyframeChannel channel : replay.properties.properties.values())
            {
                channel.insertSpace(cursor, amount);
            }
        }
    }

    private void applyMove()
    {
        if (this.film == null)
        {
            return;
        }

        int topLayer = this.film.camera.getTopLayer() + 1;
        int duration = this.film.camera.calculateDuration();
        double dx = this.moveX.getValue();
        double dy = this.moveY.getValue();
        double dz = this.moveZ.getValue();

        BaseValue.edit(this.film, (__) ->
        {
            TranslateClip clip = new TranslateClip();

            clip.layer.set(topLayer);
            clip.duration.set(duration);
            clip.translate.get().set(dx, dy, dz);
            __.camera.addClip(clip);

            for (Replay replay : __.replays.getList())
            {
                for (Keyframe<Double> keyframe : replay.keyframes.x.getKeyframes()) keyframe.setValue(keyframe.getValue() + dx);
                for (Keyframe<Double> keyframe : replay.keyframes.y.getKeyframes()) keyframe.setValue(keyframe.getValue() + dy);
                for (Keyframe<Double> keyframe : replay.keyframes.z.getKeyframes()) keyframe.setValue(keyframe.getValue() + dz);

                replay.actions.shift(dx, dy, dz);
            }
        });
    }

    private void fillMoveOffset(boolean round)
    {
        Vector3d offset = this.getMoveToPlayerOffset(round);

        this.moveX.setValue(offset.x);
        this.moveY.setValue(offset.y);
        this.moveZ.setValue(offset.z);
    }

    /**
     * Relative move that snaps the scene's first position keyframe onto the
     * player's current position ({@code round} optionally snaps the player's
     * position to whole coordinates) — offered through the move row's menu.
     */
    private Vector3d getMoveToPlayerOffset(boolean round)
    {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;

        if (player == null)
        {
            return new Vector3d();
        }

        Vector3d first = this.getFirstReplayPosition();
        double px = round ? Math.round(player.getX()) : player.getX();
        double py = round ? Math.round(player.getY()) : player.getY();
        double pz = round ? Math.round(player.getZ()) : player.getZ();

        return new Vector3d(px - first.x, py - first.y, pz - first.z);
    }

    private Vector3d getFirstReplayPosition()
    {
        Replay selected = this.filmPanel.replayEditor.getReplay();

        if (selected != null && (!selected.keyframes.x.isEmpty() || !selected.keyframes.y.isEmpty() || !selected.keyframes.z.isEmpty()))
        {
            return new Vector3d(
                selected.keyframes.x.isEmpty() ? 0 : selected.keyframes.x.get(0).getValue(),
                selected.keyframes.y.isEmpty() ? 0 : selected.keyframes.y.get(0).getValue(),
                selected.keyframes.z.isEmpty() ? 0 : selected.keyframes.z.get(0).getValue()
            );
        }

        if (this.film != null)
        {
            for (Replay replay : this.film.replays.getList())
            {
                if (!replay.keyframes.x.isEmpty() || !replay.keyframes.y.isEmpty() || !replay.keyframes.z.isEmpty())
                {
                    return new Vector3d(
                        replay.keyframes.x.isEmpty() ? 0 : replay.keyframes.x.get(0).getValue(),
                        replay.keyframes.y.isEmpty() ? 0 : replay.keyframes.y.get(0).getValue(),
                        replay.keyframes.z.isEmpty() ? 0 : replay.keyframes.z.get(0).getValue()
                    );
                }
            }
        }

        return new Vector3d();
    }

    private void updatePlayerButtons()
    {
        boolean hasPlayer = MinecraftClient.getInstance().player != null;

        this.replaceInventory.setEnabled(hasPlayer);
        this.applyToPlayer.setEnabled(hasPlayer);
    }

    private void updateDetails()
    {
        if (this.film == null)
        {
            return;
        }

        int replaysCount = this.film.replays.getList().size();
        int clipsCount = this.film.camera.get().size();
        int duration = this.film.camera.calculateDuration();
        String createdFormatted = Film.formatCreatedAtForDisplay(this.film.createdAt.get());

        this.nameLabel.label = L10n.lang("bbs.ui.film.details.name").format(this.film.getId());
        this.createdLabel.label = L10n.lang("bbs.ui.film.details.created").format(createdFormatted != null ? createdFormatted : "—");
        this.statsLabel.label = L10n.lang("bbs.ui.film.details.stats").format(replaysCount, clipsCount);
        this.durationLabel.label = L10n.lang("bbs.ui.film.details.duration").format(TimeUtils.formatTime(duration));
        this.timeLabel.label = L10n.lang("bbs.ui.film.details.time_spent").format(this.formatTimeSpent(this.film.timeSpentActive.get()));
    }

    private String formatTimeSpent(long ticks)
    {
        long seconds = ticks / 20;
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;

        return String.format("%02d:%02d:%02d", hours, minutes, secs);
    }

    private static UILabel styleDetailRow(UILabel label)
    {
        return label.background(BBSSettings.primaryColor(Colors.A12));
    }

    @Override
    public void render(UIContext context)
    {
        super.render(context);

        /* Keep the live stats (time spent, counts) and the player-only buttons fresh. */
        if (this.film != null && System.currentTimeMillis() - this.lastDetailsUpdate >= 1000)
        {
            this.updateDetails();
            this.updatePlayerButtons();
            this.lastDetailsUpdate = System.currentTimeMillis();
        }
    }
}
