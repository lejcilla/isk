package com.antinatural.client;

import software.bernie.geckolib.core.molang.LazyVariable;
import software.bernie.geckolib.core.molang.MolangParser;

/** Registers the Molang variables used by the converted Bedrock animations before they are parsed. */
public final class ClientInit {
    public static final String[] VARIABLES = {"variable.tilt", "variable.updown", "variable.uphill_pitch", "variable.head_x_rotation"};

    private ClientInit() {}

    public static void init() {
        for (String v : VARIABLES) MolangParser.INSTANCE.register(new LazyVariable(v, 0));
    }
}
