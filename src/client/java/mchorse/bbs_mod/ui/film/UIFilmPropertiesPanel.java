package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.film.Film;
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
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

import java.util.function.Consumer;

/**
 * Film property editor — a docked panel that gathers the film-wide tools that
 * used to live in the film options ({@link UIFilmPanel#openFilmMenu}) context
 * menu, grouped into collapsible sections: configuring the recorded player's
 * stats, the film's relative coordinates (its world origin), and viewing/editing
 * the film's details. It
 * shares a dock cell with the replay properties panel, so the two sit side by
 * side as tabs.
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

    /* Relative coordinates */
    public UITrackpad relativeX;
    public UITrackpad relativeY;
    public UITrackpad relativeZ;

    /* Details */
    private static final int DETAIL_MARGIN = 3;

    public UITextarea<TextLine> description;
    public UILabel createdValue;
    public UILabel timeValue;

    private long lastDetailsUpdate;

    public UIFilmPropertiesPanel(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;

        this.properties = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING,
            this.createDetailsSection(),
            this.createRelativeSection(),
            this.createPlayerSection()
        );

        this.properties.full(this);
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

        UISection section = new UISection(UIKeys.FILM_PLAYER_SETTINGS_TITLE, false);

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

    private UISection createRelativeSection()
    {
        this.relativeX = new UITrackpad((v) -> this.edit((f) -> BaseValue.edit(f.relativeCoordinates, (value) -> value.get().x = v)));
        this.relativeY = new UITrackpad((v) -> this.edit((f) -> BaseValue.edit(f.relativeCoordinates, (value) -> value.get().y = v)));
        this.relativeZ = new UITrackpad((v) -> this.edit((f) -> BaseValue.edit(f.relativeCoordinates, (value) -> value.get().z = v)));

        this.relativeX.integer().tooltip(UIKeys.FILM_RELATIVE_DESCRIPTION);
        this.relativeY.integer().tooltip(UIKeys.FILM_RELATIVE_DESCRIPTION);
        this.relativeZ.integer().tooltip(UIKeys.FILM_RELATIVE_DESCRIPTION);

        UIElement row = UI.row(this.relativeX, this.relativeY, this.relativeZ);

        row.context((menu) ->
        {
            menu.action(Icons.DOWNLOAD, UIKeys.FILM_RELATIVE_CONTEXT_FILL, this::fillRelativeToPlayer);
        });

        UISection section = new UISection(UIKeys.FILM_RELATIVE_TITLE, true);

        section.fields.add(row);
        section.rememberAs("film_props_relative");

        return section;
    }

    private UISection createDetailsSection()
    {
        UILabel descriptionHeading = UI.label(L10n.lang("bbs.ui.film.details.description"));
        descriptionHeading.marginTop(DETAIL_MARGIN);

        this.description = new UITextarea<>((t) ->
        {
            if (this.film != null)
            {
                this.film.description.set(t);
            }
        });
        this.description.background().wrap(true).padding(8);
        this.description.h(88);

        this.createdValue = UI.label(IKey.EMPTY);
        this.timeValue = UI.label(IKey.EMPTY);

        UISection section = new UISection(L10n.lang("bbs.ui.film.details.button"), true);

        section.fields.add(
            this.createDetailPair(L10n.lang("bbs.ui.film.details.time_spent"), this.timeValue),
            this.createDetailPair(L10n.lang("bbs.ui.film.details.created"), this.createdValue),
            descriptionHeading,
            this.description
        );
        section.rememberAs("film_props_details");

        return section;
    }

    /**
     * A read-only detail shown as a dim caption with its value on the line below,
     * grouped tightly so the pair reads as one unit, with a top margin separating it
     * from whatever sits above. Used for the film's creation date and the time spent
     * editing it.
     */
    private UIElement createDetailPair(IKey caption, UILabel value)
    {
        UIElement pair = UI.column(2, UI.label(caption), value.color(() -> BBSColors.primaryColor(Colors.A100), false));

        pair.marginTop(DETAIL_MARGIN);

        return pair;
    }

    public void setFilm(Film film)
    {
        this.film = film;
        this.properties.setVisible(film != null);
        this.refresh();
    }

    /**
     * Re-read every field from the current film. Called on film switch and after
     * undo/redo — these plain (non-keyframable) fields don't self-sync from their
     * values each frame the way the keyframable clip/replay fields do, so without
     * this an undo restores the data but leaves the widgets showing stale values.
     */
    public void refresh()
    {
        if (this.film != null)
        {
            this.hp.setValue(this.film.hp.get());
            this.hunger.setValue(this.film.hunger.get());
            this.xpLevel.setValue(this.film.xpLevel.get());
            this.xpProgress.setValue(this.film.xpProgress.get());
            this.mobRecordingRadius.setValue(this.film.mobRecordingRadius.get());
            this.relativeX.setValue(this.film.relativeCoordinates.get().x);
            this.relativeY.setValue(this.film.relativeCoordinates.get().y);
            this.relativeZ.setValue(this.film.relativeCoordinates.get().z);
            this.description.setText(this.film.description.get());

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

    /**
     * Set the film's relative coordinates to the player's rounded position, which
     * relocates the whole film (all data is stored relative to these coordinates) —
     * offered through the coordinates row's context menu.
     */
    private void fillRelativeToPlayer()
    {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;

        if (player == null || this.film == null)
        {
            return;
        }

        long x = Math.round(player.getX());
        long y = Math.round(player.getY());
        long z = Math.round(player.getZ());

        this.edit((f) -> BaseValue.edit(f.relativeCoordinates, (value) -> value.get().set(x, y, z)));

        this.relativeX.setValue(x);
        this.relativeY.setValue(y);
        this.relativeZ.setValue(z);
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

        String createdFormatted = Film.formatCreatedAtForDisplay(this.film.createdAt.get());

        this.createdValue.label = IKey.constant(createdFormatted != null ? createdFormatted : "—");
        this.timeValue.label = IKey.constant(this.formatTimeSpent(this.film.timeSpentActive.get()));
    }

    private String formatTimeSpent(long ticks)
    {
        long seconds = ticks / 20;
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;

        return String.format("%02d:%02d:%02d", hours, minutes, secs);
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
