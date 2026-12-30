package patchbaymods.gridblueprints;

import bml.panels.PanelProvider;
import bml.panels.Panels;

/** The Blueprints browser as a tab of the browser side, with its button and Show action (Framework: Panels). */
public final class BlueprintsPanel implements PanelProvider {
    public BlueprintsPanel() {}

    @Override
    public void declare(Panels panels) {
        panels.view("browser", "Blueprints")
              .icon("panel_icon")
              .side("browser")
              .sideColumnShare(0.3) // its own column beside the browser side: wide enough for the preview, no manual resize
              .content(context -> BrowserView.create());
    }
}
