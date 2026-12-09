package com.zeroui.kit.theme

/** Runtime identity of the UI engine, for integrations to verify against. */
object KitVersion {
    /** Kit release; bumps with every published NEW-UI release. */
    const val VERSION: String = "2.12.2"

    /** Lowest wiring contract this kit expects from a host app (see docs/UI-INTEGRATION.md). */
    const val MIN_HOST_CONTRACT: Int = 1
}
