package com.example.cleverlikekeyboard.ime

import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.preference.PreferenceManager
import com.example.cleverlikekeyboard.R
import com.example.cleverlikekeyboard.ai.AiAction
import com.example.cleverlikekeyboard.ai.AiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CleverIME : InputMethodService(), View.OnClickListener {

    private var isShifted: Boolean = false
    private var keyboardView: View? = null
    private var suggestionStrip: LinearLayout? = null
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)
    private lateinit var aiClient: AiClient

    override fun onCreate() {
        super.onCreate()
        aiClient = AiClient(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
    }

    override fun onCreateInputView(): View {
        val inflater = LayoutInflater.from(this)
        val view = inflater.inflate(R.layout.keyboard_view, null)
        keyboardView = view
        suggestionStrip = view.findViewById(R.id.suggestionStrip)
        bindKeys(view)
        renderSuggestionChips(listOf("the", "and", "to"))
        addAiChip()
        return view
    }

    private fun bindKeys(root: View) {
        val letterIds = listOf(
            R.id.key_q, R.id.key_w, R.id.key_e, R.id.key_r, R.id.key_t,
            R.id.key_y, R.id.key_u, R.id.key_i, R.id.key_o, R.id.key_p,
            R.id.key_a, R.id.key_s, R.id.key_d, R.id.key_f, R.id.key_g,
            R.id.key_h, R.id.key_j, R.id.key_k, R.id.key_l,
            R.id.key_z, R.id.key_x, R.id.key_c, R.id.key_v, R.id.key_b,
            R.id.key_n, R.id.key_m
        )
        for (id in letterIds) {
            root.findViewById<Button>(id).setOnClickListener(this)
        }
        root.findViewById<Button>(R.id.key_backspace).setOnClickListener(this)
        root.findViewById<Button>(R.id.key_space).apply {
            setOnClickListener(this@CleverIME)
            setOnLongClickListener {
                showAiMenu()
                true
            }
        }
        root.findViewById<Button>(R.id.key_enter).setOnClickListener(this)
        root.findViewById<Button>(R.id.key_shift).setOnClickListener(this)
        root.findViewById<Button>(R.id.key_period).setOnClickListener(this)
        root.findViewById<Button>(R.id.key_comma).setOnClickListener(this)
    }

    override fun onClick(v: View?) {
        val ic = currentInputConnection ?: return
        if (v !is Button) return
        when (v.id) {
            R.id.key_backspace -> handleBackspace(ic)
            R.id.key_space -> commitText(ic, " ")
            R.id.key_enter -> sendEnter(ic)
            R.id.key_shift -> toggleShift()
            R.id.key_period -> commitText(ic, ".")
            R.id.key_comma -> commitText(ic, ",")
            else -> {
                val text = v.text.toString()
                if (text.isNotEmpty()) {
                    val commit = if (isShifted) text.uppercase() else text.lowercase()
                    commitText(ic, commit)
                }
            }
        }
        renderSuggestionChips(listOf("you", "the", "is"))
    }

    private fun handleBackspace(ic: InputConnection) {
        ic.deleteSurroundingText(1, 0)
    }

    private fun commitText(ic: InputConnection, text: String) {
        ic.commitText(text, 1)
        if (isShifted && text.matches(Regex("[a-z]"))) {
            isShifted = false
            updateKeyLabels()
        }
    }

    private fun sendEnter(ic: InputConnection) {
        val action = currentInputEditorInfo?.imeOptions ?: EditorInfo.IME_NULL
        if ((action and EditorInfo.IME_MASK_ACTION) != EditorInfo.IME_ACTION_NONE) {
            sendDefaultEditorAction(true)
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
    }

    private fun toggleShift() {
        isShifted = !isShifted
        updateKeyLabels()
    }

    private fun updateKeyLabels() {
        val root = keyboardView as? LinearLayout ?: return
        val letterIds = listOf(
            R.id.key_q, R.id.key_w, R.id.key_e, R.id.key_r, R.id.key_t,
            R.id.key_y, R.id.key_u, R.id.key_i, R.id.key_o, R.id.key_p,
            R.id.key_a, R.id.key_s, R.id.key_d, R.id.key_f, R.id.key_g,
            R.id.key_h, R.id.key_j, R.id.key_k, R.id.key_l,
            R.id.key_z, R.id.key_x, R.id.key_c, R.id.key_v, R.id.key_b,
            R.id.key_n, R.id.key_m
        )
        for (id in letterIds) {
            val b = root.findViewById<Button>(id)
            val label = b.text.toString()
            b.text = if (isShifted) label.uppercase() else label.lowercase()
        }
    }

    private fun renderSuggestionChips(words: List<String>) {
        val strip = suggestionStrip ?: return
        strip.removeAllViews()
        val padding = resources.displayMetrics.density * 8
        for (w in words) {
            val tv = TextView(this)
            tv.text = w
            tv.setTextColor(0xFFFFFFFF.toInt())
            tv.setPadding(padding.toInt(), padding.toInt() / 2, padding.toInt(), padding.toInt() / 2)
            tv.background = getDrawable(android.R.drawable.btn_default_small)
            tv.setOnClickListener {
                currentInputConnection?.commitText(w + " ", 1)
            }
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.marginEnd = (resources.displayMetrics.density * 6).toInt()
            strip.addView(tv, lp)
        }
    }

    private fun addAiChip() {
        val strip = suggestionStrip ?: return
        val tv = TextView(this)
        tv.text = "AI"
        tv.contentDescription = "AI actions"
        tv.setTextColor(0xFFBB86FC.toInt())
        tv.setPadding(16, 8, 16, 8)
        tv.background = getDrawable(android.R.drawable.btn_default_small)
        tv.setOnClickListener { showAiMenu(anchor = tv) }
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        strip.addView(tv, 0, lp)
    }

    private fun showAiMenu(anchor: View? = null) {
        val strip = suggestionStrip ?: return
        // Simple inline menu: reuse chips to present options
        val options = listOf(
            AiAction.REWRITE, AiAction.SHORTEN, AiAction.EXPAND, AiAction.FIX_GRAMMAR, AiAction.TRANSLATE_EN
        )
        strip.removeAllViews()
        for (opt in options) {
            val tv = TextView(this)
            tv.text = opt.display
            tv.setTextColor(0xFFFFFFFF.toInt())
            tv.setPadding(16, 8, 16, 8)
            tv.background = getDrawable(android.R.drawable.btn_default_small)
            tv.setOnClickListener { performAiAction(opt) }
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.marginEnd = (resources.displayMetrics.density * 6).toInt()
            strip.addView(tv, lp)
        }
    }

    private fun performAiAction(action: AiAction) {
        val ic = currentInputConnection ?: return
        // Prefer selected text; otherwise take context around cursor
        val selected = ic.getSelectedText(0)?.toString()
        val before = ic.getTextBeforeCursor(200, 0)?.toString() ?: ""
        val after = ic.getTextAfterCursor(50, 0)?.toString() ?: ""
        val target = when {
            !selected.isNullOrBlank() -> selected
            before.isNotBlank() -> before.takeLast(140)
            else -> ""
        }
        if (target.isBlank()) return

        // Show working state
        renderSuggestionChips(listOf("…"))
        // Launch network/local transform
        serviceScope.launch {
            val result = aiClient.transform(action.instruction, target)
            // Replace selection if present, else replace last chunk of before-cursor text
            if (!selected.isNullOrBlank()) {
                ic.commitText(result, 1)
            } else {
                // Delete the part we used and insert result
                val countToDelete = target.length
                ic.deleteSurroundingText(countToDelete, 0)
                ic.commitText(result, 1)
                if (after.startsWith(" ").not()) ic.commitText(" ", 1)
            }
            renderSuggestionChips(listOf("the", "and", "to"))
        }
    }
}
