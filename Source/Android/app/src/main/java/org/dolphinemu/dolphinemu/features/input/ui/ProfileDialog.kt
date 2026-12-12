// SPDX-License-Identifier: GPL-2.0-or-later

package org.dolphinemu.dolphinemu.features.input.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.divider.MaterialDividerItemDecoration
import org.dolphinemu.dolphinemu.databinding.DialogAdvancedMappingBinding
import org.dolphinemu.dolphinemu.databinding.DialogInputProfilesBinding
import org.dolphinemu.dolphinemu.features.settings.ui.MenuTag
import org.dolphinemu.dolphinemu.features.settings.ui.SettingsActivityView
import org.dolphinemu.dolphinemu.features.input.model.controlleremu.ControlGroup
import org.dolphinemu.dolphinemu.features.input.model.controlleremu.ControlReference
import org.dolphinemu.dolphinemu.features.input.model.controlleremu.EmulatedController
import org.dolphinemu.dolphinemu.features.input.model.controlleremu.UmbrellaWiimoteSetup
import org.dolphinemu.dolphinemu.utils.SerializableHelper.serializable

class ProfileDialog : BottomSheetDialogFragment() {
    private lateinit var presenter: ProfileDialogPresenter
    private lateinit var menuTag: MenuTag

    private var _binding: DialogInputProfilesBinding? = null
    private val binding get() = _binding!!

    override fun onCreate(savedInstanceState: Bundle?) {
        menuTag = requireArguments().serializable<MenuTag>(KEY_MENU_TAG)!!

        presenter = ProfileDialogPresenter(this, menuTag)

        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogInputProfilesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        if (menuTag == MenuTag.WIIMOTE_1) {
            binding.umbrellaSetup.visibility = View.VISIBLE
            binding.umbrellaSetup.setOnClickListener {
                val saved = UmbrellaWiimoteSetup.configureAndSave(menuTag.subType)
                if (saved) {
                    (requireActivity() as SettingsActivityView).onControllerSettingsChanged()
                    Toast.makeText(
                        requireContext(),
                        R.string.umbrella_setup_success,
                        Toast.LENGTH_SHORT
                    ).show()
                    dismiss()
                } else {
                    Toast.makeText(
                        requireContext(),
                        R.string.umbrella_setup_failed,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

            binding.umbrellaRightStick.visibility = View.VISIBLE
            binding.umbrellaRightStick.setOnClickListener {
                startRightStickBinding()
            }

            binding.umbrellaMotionAiming.visibility = View.VISIBLE
            binding.umbrellaMotionAiming.setOnClickListener {
                val controller = EmulatedController.getWiimote(menuTag.subType)
                val motionCursor = (0 until controller.getGroupCount())
                    .asSequence()
                    .map { controller.getGroup(it) }
                    .firstOrNull { it.getGroupType() == ControlGroup.TYPE_IMU_CURSOR }
                if (motionCursor == null) {
                    Toast.makeText(
                        requireContext(),
                        R.string.umbrella_motion_aiming_failed,
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }

                val enable = !motionCursor.getEnabled()
                val saved = UmbrellaWiimoteSetup.configureMotionAimingAndSave(
                    menuTag.subType,
                    enable
                )
                if (saved) {
                    (requireActivity() as SettingsActivityView).onControllerSettingsChanged()
                    Toast.makeText(
                        requireContext(),
                        if (enable) R.string.umbrella_motion_aiming_enabled
                        else R.string.umbrella_motion_aiming_disabled,
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(
                        requireContext(),
                        R.string.umbrella_motion_aiming_failed,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        binding.profileList.adapter = ProfileAdapter(requireContext(), presenter)
        binding.profileList.layoutManager = LinearLayoutManager(context)
        val divider = MaterialDividerItemDecoration(requireActivity(), LinearLayoutManager.VERTICAL)
        divider.isLastItemDecorated = false
        binding.profileList.addItemDecoration(divider)

        BottomSheetBehavior.from<View>(view.parent as View).state =
            BottomSheetBehavior.STATE_EXPANDED
    }

    private fun startRightStickBinding() {
        val controller = EmulatedController.getWiimote(menuTag.subType)
        val cursor = (0 until controller.getGroupCount())
            .asSequence()
            .map { controller.getGroup(it) }
            .firstOrNull { it.getGroupType() == ControlGroup.TYPE_CURSOR }

        if (cursor == null || cursor.getControlCount() < 4) {
            Toast.makeText(
                requireContext(),
                R.string.umbrella_right_stick_failed,
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val references = (0 until 4).map {
            cursor.getControl(it).getControlReference()
        }
        if (references.any { !it.isInput() }) {
            Toast.makeText(
                requireContext(),
                R.string.umbrella_right_stick_failed,
                Toast.LENGTH_LONG
            ).show()
            return
        }

        showRightStickBindingStep(controller, references, MutableList(4) { references[it].getExpression() }, 0)
    }

    private fun showRightStickBindingStep(
        controller: EmulatedController,
        references: List<ControlReference>,
        expressions: MutableList<String>,
        step: Int
    ) {
        val title = when (step) {
            0 -> R.string.umbrella_bind_up
            1 -> R.string.umbrella_bind_down
            2 -> R.string.umbrella_bind_left
            else -> R.string.umbrella_bind_right
        }
        val mappingBinding = DialogAdvancedMappingBinding.inflate(layoutInflater)
        val mappingDialog = AdvancedMappingDialog(
            requireContext(),
            mappingBinding,
            references[step],
            controller
        )
        mappingDialog.setView(mappingBinding.root)
        mappingDialog.setTitle(title)
        mappingDialog.setButton(AlertDialog.BUTTON_POSITIVE, getString(android.R.string.ok)) { _, _ ->
            expressions[step] = mappingDialog.expression
            if (step < references.lastIndex) {
                showRightStickBindingStep(controller, references, expressions, step + 1)
            } else {
                val saved = UmbrellaWiimoteSetup.configureRightStickAndSave(
                    menuTag.subType,
                    expressions
                )
                if (saved) {
                    (requireActivity() as SettingsActivityView).onControllerSettingsChanged()
                    Toast.makeText(
                        requireContext(),
                        R.string.umbrella_right_stick_success,
                        Toast.LENGTH_SHORT
                    ).show()
                    dismiss()
                } else {
                    Toast.makeText(
                        requireContext(),
                        R.string.umbrella_right_stick_failed,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
        mappingDialog.setButton(AlertDialog.BUTTON_NEGATIVE, getString(android.R.string.cancel), null)
        mappingDialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val KEY_MENU_TAG = "menu_tag"

        @JvmStatic
        fun create(menuTag: MenuTag): ProfileDialog {
            val dialog = ProfileDialog()
            val args = Bundle()
            args.putSerializable(KEY_MENU_TAG, menuTag)
            dialog.arguments = args
            return dialog
        }
    }
}
