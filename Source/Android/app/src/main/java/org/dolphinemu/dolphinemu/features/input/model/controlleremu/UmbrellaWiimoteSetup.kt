// SPDX-License-Identifier: GPL-2.0-or-later

package org.dolphinemu.dolphinemu.features.input.model.controlleremu

import java.io.File

/**
 * Small setup helpers for the Umbrella Chronicles control profile.
 *
 * Dolphin owns the controller and profile serialization. These helpers deliberately use the
 * existing EmulatedController/ControlGroup API instead of introducing a parallel JNI interface.
 */
object UmbrellaWiimoteSetup {
    /**
     * Selects the Nunchuk attachment on a Wii Remote.
     *
     * The attachment index follows WiimoteEmu.cpp, where None is registered first and Nunchuk
     * second. Returns false if the supplied controller does not expose a compatible group.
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
     * Enables Dolphin's built-in relative IR cursor mode and disables cursor auto-hide.
     *
     * Cursor.cpp registers its numeric settings in this order:
     * vertical offset, total yaw, total pitch, relative input, auto-hide.
     * The type and count checks make this fail closed if Dolphin changes that layout.
     */
    @JvmStatic
    fun enableRelativeAiming(controller: EmulatedController): Boolean {
        for (index in 0 until controller.getGroupCount()) {
            val group = controller.getGroup(index)
            if (group.getGroupType() != ControlGroup.TYPE_CURSOR) {
                continue
            }

            if (group.getNumericSettingCount() <= AUTO_HIDE_SETTING_INDEX) {
                return false
            }

            val relativeInput = group.getNumericSetting(RELATIVE_INPUT_SETTING_INDEX)
            val autoHide = group.getNumericSetting(AUTO_HIDE_SETTING_INDEX)
            if (relativeInput.getType() != NumericSetting.TYPE_BOOLEAN ||
                autoHide.getType() != NumericSetting.TYPE_BOOLEAN
            ) {
                return false
            }

            relativeInput.setBooleanValue(true)
            autoHide.setBooleanValue(false)
            return relativeInput.getBooleanValue() && !autoHide.getBooleanValue()
        }

        return false
    }

    /**
     * Applies the four directional bindings for Dolphin's Wii IR cursor.
     *
     * Expressions must be valid Dolphin input expressions in this order:
     * up, down, left, right. The order matches Cursor.cpp's named directions;
     * Cursor computes X as right-left and Y as up-down.
     *
     * This deliberately accepts expressions produced by Dolphin's existing advanced
     * mapping UI instead of guessing Android gamepad axis names.
     */
    @JvmStatic
    fun applyRightStickBindings(
        controller: EmulatedController,
        expressions: List<String>
    ): Boolean {
        if (expressions.size != CURSOR_DIRECTION_COUNT ||
            expressions.any { it.isBlank() }
        ) {
            return false
        }

        val cursor = (0 until controller.getGroupCount())
            .asSequence()
            .map { controller.getGroup(it) }
            .firstOrNull { it.getGroupType() == ControlGroup.TYPE_CURSOR }
            ?: return false

        if (cursor.getControlCount() < CURSOR_DIRECTION_COUNT) {
            return false
        }

        val references = (0 until CURSOR_DIRECTION_COUNT)
            .map { cursor.getControl(it).getControlReference() }

        if (references.any { !it.isInput() }) {
            return false
        }

        val previousExpressions = references.map { it.getExpression() }
        for (index in references.indices) {
            if (references[index].setExpression(expressions[index]) != null) {
                // Restore every reference in case a later expression was invalid.
                references.indices.forEach { restoreIndex ->
                    references[restoreIndex].setExpression(previousExpressions[restoreIndex])
                    controller.updateSingleControlReference(references[restoreIndex])
                }
                return false
            }
        }

        references.forEach(controller::updateSingleControlReference)
        return true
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

    /**
     * Applies the right-stick directional expressions and persists the Umbrella profile.
     */
    @JvmStatic
    fun configureRightStickAndSave(
        controllerIndex: Int,
        expressions: List<String>,
        profileName: String = DEFAULT_PROFILE_NAME
    ): Boolean {
        val safeName = profileName.trim()
            .replace(Regex("[^A-Za-z0-9 _-]"), "_")
            .trim()
        if (safeName.isEmpty()) {
            return false
        }

        val controller = EmulatedController.getWiimote(controllerIndex)
        val cursor = (0 until controller.getGroupCount())
            .asSequence()
            .map { controller.getGroup(it) }
            .firstOrNull { it.getGroupType() == ControlGroup.TYPE_CURSOR }
            ?: return false
        if (cursor.getControlCount() < CURSOR_DIRECTION_COUNT) {
            return false
        }
        val references = (0 until CURSOR_DIRECTION_COUNT)
            .map { cursor.getControl(it).getControlReference() }
        if (references.any { !it.isInput() }) {
            return false
        }
        val previousExpressions = references.map { it.getExpression() }

        return try {
            val directory = File(controller.getUserProfileDirectoryPath())
            if (!directory.exists() && !directory.mkdirs()) {
                return false
            }

            if (!applyRightStickBindings(controller, expressions)) {
                return false
            }

            val profile = File(directory, "$safeName.ini")
            saveProfile(controller, profile.absolutePath)
            val saved = profile.isFile && profile.length() > 0L
            if (!saved) {
                references.forEachIndexed { index, reference ->
                    reference.setExpression(previousExpressions[index])
                    controller.updateSingleControlReference(reference)
                }
            }
            saved
        } catch (_: Exception) {
            references.forEachIndexed { index, reference ->
                reference.setExpression(previousExpressions[index])
                controller.updateSingleControlReference(reference)
            }
            false
        }
    }

    /**
     * Enables or disables Dolphin's built-in motion-based IR cursor and persists the profile.
     *
     * Android defaults this group to disabled because motion pointing can take priority over
     * touch pointing. Keep it opt-in so touch remains the default/fallback.
     */
    @JvmStatic
    fun configureMotionAimingAndSave(
        controllerIndex: Int,
        enabled: Boolean,
        profileName: String = DEFAULT_PROFILE_NAME
    ): Boolean {
        val safeName = profileName.trim()
            .replace(Regex("[^A-Za-z0-9 _-]"), "_")
            .trim()
        if (safeName.isEmpty()) {
            return false
        }

        val controller = EmulatedController.getWiimote(controllerIndex)
        val motionCursor = (0 until controller.getGroupCount())
            .asSequence()
            .map { controller.getGroup(it) }
            .firstOrNull { it.getGroupType() == ControlGroup.TYPE_IMU_CURSOR }
            ?: return false
        val previousEnabled = motionCursor.getEnabled()

        return try {
            val directory = File(controller.getUserProfileDirectoryPath())
            if (!directory.exists() && !directory.mkdirs()) {
                return false
            }

            motionCursor.setEnabled(enabled)
            controller.updateSingleControlReference(
                motionCursor.getControl(0).getControlReference()
            )
            val profile = File(directory, "$safeName.ini")
            saveProfile(controller, profile.absolutePath)
            val saved = profile.isFile && profile.length() > 0L
            if (!saved) {
                motionCursor.setEnabled(previousEnabled)
            }
            saved
        } catch (_: Exception) {
            motionCursor.setEnabled(previousEnabled)
            false
        }
    }

    /**
     * Configures Wii Remote 1 for the game and writes a normal Dolphin INI profile.
     *
     * The profile is saved in Dolphin's user profile directory for this controller.
     * Returns false when the controller layout is incompatible or the file cannot be written.
     */
    @JvmStatic
    fun configureAndSave(controllerIndex: Int, profileName: String = DEFAULT_PROFILE_NAME): Boolean {
        val safeName = profileName.trim()
            .replace(Regex("[^A-Za-z0-9 _-]"), "_")
            .trim()
        if (safeName.isEmpty()) {
            return false
        }

        val controller = EmulatedController.getWiimote(controllerIndex)
        if (!selectNunchuk(controller) || !enableRelativeAiming(controller)) {
            return false
        }

        val directory = File(controller.getUserProfileDirectoryPath())
        if (!directory.exists() && !directory.mkdirs()) {
            return false
        }

        val profile = File(directory, "$safeName.ini")
        saveProfile(controller, profile.absolutePath)
        return profile.isFile && profile.length() > 0L
    }

    private const val DEFAULT_PROFILE_NAME = "Umbrella Chronicles"
    private const val NUNCHUK_ATTACHMENT_INDEX = 1
    private const val RELATIVE_INPUT_SETTING_INDEX = 3
    private const val AUTO_HIDE_SETTING_INDEX = 4
    private const val CURSOR_DIRECTION_COUNT = 4
}
