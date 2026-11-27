package script.systems.gcw;

import script.*;
import script.library.*;

/**
 * Per-player half of the Evolve Force Ranking System.  It only does periodic
 * bookkeeping: weekly decay, the weekly cap rollover and rank/title repair.
 * The rules themselves live in script.library.frs_evolve.
 */
public class player_frs_evolve extends script.base_script
{
    public player_frs_evolve()
    {
    }

    public static final String SCRIPT = "systems.gcw.player_frs_evolve";
    public static final int MAINTENANCE_INTERVAL = 3600;

    public int OnAttach(obj_id self) throws InterruptedException
    {
        return startMaintenance(self);
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        return startMaintenance(self);
    }

    private int startMaintenance(obj_id self) throws InterruptedException
    {
        if (!frs_evolve.isEnabled() || !frs_evolve.isForceRanked(self))
        {
            detachScript(self, SCRIPT);
            return SCRIPT_OVERRIDE;
        }
        frs_evolve.applyWeeklyMaintenance(self);
        frs_evolve.refreshRank(self);
        messageTo(self, "handleFrsMaintenance", null, MAINTENANCE_INTERVAL, false);
        return SCRIPT_CONTINUE;
    }

    public int handleFrsMaintenance(obj_id self, dictionary params) throws InterruptedException
    {
        if (!frs_evolve.isEnabled() || !frs_evolve.isForceRanked(self))
        {
            detachScript(self, SCRIPT);
            return SCRIPT_OVERRIDE;
        }
        frs_evolve.applyWeeklyMaintenance(self);
        frs_evolve.refreshRank(self);
        messageTo(self, "handleFrsMaintenance", null, MAINTENANCE_INTERVAL, false);
        return SCRIPT_CONTINUE;
    }
}
