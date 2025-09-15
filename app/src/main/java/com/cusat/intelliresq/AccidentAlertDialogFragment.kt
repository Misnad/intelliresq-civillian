package com.cusat.intelliresq

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.Toast
import androidx.fragment.app.DialogFragment

class AccidentAlertDialogFragment : DialogFragment() {

    interface AccidentDialogListener {
        fun onDialogIgnoreClick(dialog: DialogFragment)
        fun onDialogAlternateRouteClick(dialog: DialogFragment)
    }

    var listener: AccidentDialogListener? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the custom layout
        val view = inflater.inflate(R.layout.dialog_accident_alert, container, false)

        // Set up button click listeners
        val ignoreButton: Button = view.findViewById(R.id.button_ignore)
        val alternateRouteButton: Button = view.findViewById(R.id.button_alternate_route)

        ignoreButton.setOnClickListener {
            listener?.onDialogIgnoreClick(this)
            dismiss() // Close the dialog
        }

        alternateRouteButton.setOnClickListener {
            listener?.onDialogAlternateRouteClick(this)
            dismiss() // Close the dialog
        }

        return view
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        // Request a window without the title bar for a cleaner look with custom layout
        dialog.window?.requestFeature(Window.FEATURE_NO_TITLE)
        return dialog
    }

    override fun onStart() {
        super.onStart()

        dialog?.window?.apply {
            // Make the dialog background transparent to show the rounded corners of our custom layout
            setBackgroundDrawableResource(android.R.color.transparent)
            // Set layout parameters for the dialog window (optional, but good for consistency)
            setLayout(1000, ViewGroup.LayoutParams.WRAP_CONTENT)
            // Attributes for dimming the background can also be set here if needed
        }
    }

    companion object {
        const val TAG = "AccidentAlertDialog"

        fun newInstance(): AccidentAlertDialogFragment {
            return AccidentAlertDialogFragment()
        }
    }
}
