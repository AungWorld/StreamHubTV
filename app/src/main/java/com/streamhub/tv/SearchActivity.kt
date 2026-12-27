package com.streamhub.tv

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout

class SearchActivity : Activity() {

    companion object {
        private const val SUGGESTIONS = "suggestions"

        fun start(context: Context) {
            context.startActivity(Intent(context, SearchActivity::class.java))
        }
    }

    private lateinit var input: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersive()
        setContentView(R.layout.activity_search)

        input = findViewById(R.id.searchInput)
        val searchButton = findViewById<Button>(R.id.searchButton)
        val suggestions = findViewById<LinearLayout>(R.id.suggestions)

        listOf(
            "His Girl Friday",
            "Night of the Living Dead",
            "Bonanza",
            "The Beverly Hillbillies"
        ).forEach { title ->
            val chip = Button(this, null, 0, R.style.Widget_StreamHub_Pill)
            chip.text = title
            chip.setOnClickListener {
                input.setText(title)
                runSearch()
            }
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(40)
            ).apply { marginEnd = dp(10) }
            suggestions.addView(chip, params)
        }

        searchButton.setOnClickListener { runSearch() }

        input.setOnClickListener {
            input.requestFocus()
            showKeyboard()
        }

        input.setOnEditorActionListener { _, actionId, event ->
            val enter = event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN
            if (actionId == EditorInfo.IME_ACTION_SEARCH || enter) {
                runSearch()
                true
            } else {
                false
            }
        }

        input.requestFocus()
    }

    private fun runSearch() {
        val query = input.text.toString().trim()
        if (query.isEmpty()) {
            input.requestFocus()
            showKeyboard()
            return
        }
        hideKeyboard()
        BrowseActivity.start(this, BrowseActivity.MODE_SEARCH, query)
    }

    private fun showKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(input.windowToken, 0)
    }
}
