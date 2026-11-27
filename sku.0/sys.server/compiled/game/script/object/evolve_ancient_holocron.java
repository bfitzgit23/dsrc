package script.object;

import script.*;
import script.library.*;

/**
 * The Ancient Knowledge of the Force holocron: the item that performs Evolve's
 * two step Jedi unlock.  It is created by jedi_path_evolve when the Path of the
 * Jedi is complete and destroyed once the character has become a Jedi.
 */
public class evolve_ancient_holocron extends script.base_script
{
    public evolve_ancient_holocron()
    {
    }

    public static final string_id SID_USE = new string_id("ui_radial", "item_use");

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        mi.addRootMenu(menu_info_types.ITEM_USE, SID_USE);
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != menu_info_types.ITEM_USE)
        {
            return SCRIPT_CONTINUE;
        }
        if (getContainedBy(self) != utils.getInventoryContainer(player))
        {
            return SCRIPT_CONTINUE;
        }
        if (jedi_path_evolve.convertToJedi(player))
        {
            destroyObject(self);
            return SCRIPT_CONTINUE;
        }
        if (!jedi_path_evolve.isUnlockComplete(player))
        {
            sendSystemMessage(player, "The holocron stays dark. Your trial is not finished.", null);
            jedi_path_evolve.sendProgress(player);
            return SCRIPT_CONTINUE;
        }
        if (!jedi_path_evolve.isApproved(player))
        {
            jedi_path_evolve.approveUnlock(player);
            return SCRIPT_CONTINUE;
        }
        sendSystemMessage(player, "You have already claimed the unlocked slot. Use the holocron again after you log back in.", null);
        return SCRIPT_CONTINUE;
    }
}
