// SPDX-License-Identifier: GPL-2.0-or-later

package org.dolphinemu.dolphinemu.features.input.model.controlleremu

/**
 * Small setup helpers for the Umbrella Chronicles control profile.
 *
 * Dolphin owns the controller and profile serialization. This class deliberately uses the
 * existing EmulatedController/ControlGroup API instead of introducing a parallel JNI interface.
 */
object UmbrellaWiimoteSetup {
    /**
     * Selects the Nunchuk attachment on a Wii Remote.
     *
     * The attachment index follows WiimoteEmu.cpp, where None is registered first and Nunchuk
     * second. Returns false if the supplied controller does not expose an attachment group.
     */
    @JvmStatic
    fun selectNunchuk(controller: EmulatedController): Boolean {
        for (index in 0 until controller.getGroupCount()) {
            val group = controller.getGroup(index)
            if (group.getGroupType() == ControlGroup.TYPE_ATTACHMENTS) {
                val selection = group.getAttachmentSetting()
                if (selection.getType() != NumericSetting.TYPE_INT) {
                    return false
                }

                selection.setIntValue(NUNCHUK_ATTACHMENT_INDEX)
                return selection.getIntValue() == NUNCHUK_ATTACHMENT_INDEX
            }
        }

        return false
    }

    /**
     * Persists the controller through Dolphin's native INI profile implementation.
     * [profilePath] must be a path accepted by EmulatedController.saveProfile.
     */
    @JvmStatic
    fun saveProfile(controller: EmulatedController, profilePath: String) {
        require(profilePath.isNotBlank()) { "Profile path must not be blank" }
        controller.saveProfile(profilePath)
    }

    private const val NUNCHUK_ATTACHMENT_INDEX = 1
}
