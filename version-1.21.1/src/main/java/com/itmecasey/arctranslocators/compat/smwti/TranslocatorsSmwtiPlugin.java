package com.itmecasey.arctranslocators.compat.smwti;

import com.itmecasey.arctranslocators.compat.InfoLines;
import com.itmecasey.smwti.api.CommonRegistration;
import com.itmecasey.smwti.api.ISmwtiPlugin;
import com.itmecasey.smwti.api.SmwtiPlugin;

/** Show Me What This Is finds this by its annotation, so nothing here loads without it. */
@SmwtiPlugin
public class TranslocatorsSmwtiPlugin implements ISmwtiPlugin {
    @Override
    public void register(CommonRegistration registration) {
        registration.serverBlock((tooltip, level, pos, entity, detailed) -> InfoLines.lines(entity).forEach(tooltip::add));
    }
}
