package com.example.baitap3

import android.animation.ObjectAnimator
import android.content.ClipData
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.DragEvent
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import com.google.android.material.snackbar.Snackbar

class MainActivity : AppCompatActivity() {

    private lateinit var toolbar: Toolbar
    private lateinit var editTextNote: EditText
    private lateinit var buttonAdd: Button
    private lateinit var buttonThemeToggle: Button
    private lateinit var scrollViewNotes: ScrollView
    private lateinit var linearLayoutNotes: LinearLayout
    private lateinit var imageViewTrash: ImageView
    private lateinit var dragOverlay: FrameLayout
    private lateinit var trashHighlight: View

    private var selectedNote: TextView? = null
    private var deletedNoteText: String? = null
    private var deletedNotePosition: Int = -1

    private lateinit var sharedPreferences: SharedPreferences
    private val PREFS_NAME = "NoteBoardPrefs"
    private val NOTES_KEY = "saved_notes"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)

        initializeViews()
        setupToolbar()
        setupEventListeners()
        setupDragAndDrop()

        restoreSavedNotes()
    }

    private fun initializeViews() {
        toolbar = findViewById(R.id.toolbar)
        editTextNote = findViewById(R.id.editTextNote)
        buttonAdd = findViewById(R.id.buttonAdd)
        buttonThemeToggle = findViewById(R.id.buttonThemeToggle)
        scrollViewNotes = findViewById(R.id.scrollViewNotes)
        linearLayoutNotes = findViewById(R.id.linearLayoutNotes)
        imageViewTrash = findViewById(R.id.imageViewTrash)
        dragOverlay = findViewById(R.id.dragOverlay)
        trashHighlight = findViewById(R.id.trashHighlight)
    }

    private fun setupToolbar() {
        setSupportActionBar(toolbar)
        supportActionBar?.title = getString(R.string.toolbar_title)
    }

    private fun setupEventListeners() {
        buttonAdd.setOnClickListener {
            addNote()
        }

        buttonThemeToggle.setOnClickListener {
            toggleTheme()
        }

        editTextNote.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                buttonAdd.isEnabled = !s.isNullOrBlank()
            }
        })

        updateThemeToggleButton()
    }

    private fun addNote() {
        val noteText = editTextNote.text.toString().trim()
        if (noteText.isNotEmpty()) {
            val noteView = createNoteView(noteText)
            linearLayoutNotes.addView(noteView)
            editTextNote.text.clear()

            scrollViewNotes.post {
                scrollViewNotes.fullScroll(View.FOCUS_DOWN)
            }
        }
    }

    private fun createNoteView(text: String): TextView {
        val noteView = TextView(this).apply {
            this.text = text
            setBackgroundResource(R.drawable.note_background)
            setPadding(48, 48, 48, 48)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.note_text))
            textSize = 16f
            setLineSpacing(6f, 1f)

            isClickable = true
            isFocusable = true
            isLongClickable = true

            val layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 24
            }
            this.layoutParams = layoutParams
        }

        setupNoteEvents(noteView)
        return noteView
    }

    private fun setupNoteEvents(noteView: TextView) {
        noteView.setOnLongClickListener { view ->
            Log.d("MainActivity", "Long click detected on note: ${noteView.text}")
            Log.d("MainActivity", "View clickable: ${view.isClickable}, longClickable: ${view.isLongClickable}")
            selectNote(noteView)
            startNoteDrag(view as TextView)
            true
        }

        noteView.setOnClickListener {
            Log.d("MainActivity", "Click detected on note: ${noteView.text}")
            if (selectedNote == noteView) {
                selectedNote?.setBackgroundResource(R.drawable.note_background)
                selectedNote = null
            }
        }
    }

    private fun selectNote(noteView: TextView) {
        selectedNote?.setBackgroundResource(R.drawable.note_background)

        selectedNote = noteView
        noteView.setBackgroundResource(R.drawable.note_background_selected)
    }

    private fun startNoteDrag(noteView: TextView) {
        Log.d("MainActivity", "Starting drag for note: ${noteView.text}")

        val clipData = ClipData.newPlainText("note", noteView.text)
        val shadowBuilder = View.DragShadowBuilder(noteView)

        showDragOverlay(true)

        val dragStarted = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            noteView.startDragAndDrop(clipData, shadowBuilder, noteView, 0)
        } else {
            @Suppress("DEPRECATION")
            noteView.startDrag(clipData, shadowBuilder, noteView, 0)
        }

        Log.d("MainActivity", "Drag started: $dragStarted")

        if (!dragStarted) {
            showDragOverlay(false)
        }
    }

    private fun showDragOverlay(show: Boolean) {
        Log.d("MainActivity", "showDragOverlay: $show")

        if (show) {
            dragOverlay.visibility = View.VISIBLE

            Log.d("MainActivity", "Drag overlay shown, trash bin is always visible")

            val pulseAnimation = ObjectAnimator.ofFloat(imageViewTrash, "scaleX", 1f, 1.2f, 1f)
            pulseAnimation.duration = 800
            pulseAnimation.repeatCount = ObjectAnimator.INFINITE
            pulseAnimation.start()

            val pulseAnimationY = ObjectAnimator.ofFloat(imageViewTrash, "scaleY", 1f, 1.2f, 1f)
            pulseAnimationY.duration = 800
            pulseAnimationY.repeatCount = ObjectAnimator.INFINITE
            pulseAnimationY.start()
        } else {
            Log.d("MainActivity", "Hiding drag overlay")
            dragOverlay.visibility = View.GONE
            trashHighlight.visibility = View.GONE

            imageViewTrash.clearAnimation()
            imageViewTrash.scaleX = 1f
            imageViewTrash.scaleY = 1f
        }
    }

    private fun setupDragAndDrop() {
        val trashDragListener = View.OnDragListener { view, event ->
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> {
                    Log.d("MainActivity", "Drag started - trash bin ready")
                    true
                }
                DragEvent.ACTION_DRAG_ENTERED -> {
                    Log.d("MainActivity", "Drag entered trash area")
                    trashHighlight.visibility = View.VISIBLE
                    ObjectAnimator.ofFloat(trashHighlight, "scaleX", 1f, 1.3f).apply {
                        duration = 200
                        start()
                    }
                    ObjectAnimator.ofFloat(trashHighlight, "scaleY", 1f, 1.3f).apply {
                        duration = 200
                        start()
                    }
                    true
                }
                DragEvent.ACTION_DRAG_EXITED -> {
                    Log.d("MainActivity", "Drag exited trash area")
                    trashHighlight.visibility = View.GONE
                    true
                }
                DragEvent.ACTION_DROP -> {
                    Log.d("MainActivity", "Note dropped on trash - attempting deletion")
                    try {
                        val draggedView = event.localState as? TextView
                        if (draggedView != null) {
                            Log.d("MainActivity", "Deleting note: ${draggedView.text}")
                            deleteNoteWithUndo(draggedView)
                        } else {
                            Log.e("MainActivity", "Dragged view is null!")
                        }
                    } catch (e: Exception) {
                        Log.e("MainActivity", "Error during drop: ${e.message}")
                    }
                    showDragOverlay(false)
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    Log.d("MainActivity", "Drag ended")
                    showDragOverlay(false)
                    true
                }
                else -> false
            }
        }

        val overlayDragListener = View.OnDragListener { view, event ->
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> {
                    Log.d("MainActivity", "Drag started - overlay ready")
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    Log.d("MainActivity", "Drag ended - overlay cleanup")
                    showDragOverlay(false)
                    true
                }
                else -> false
            }
        }

        imageViewTrash.setOnDragListener(trashDragListener)
        dragOverlay.setOnDragListener(overlayDragListener)
        trashHighlight.setOnDragListener(trashDragListener)
    }

    private fun deleteNoteWithUndo(noteView: TextView) {
        deletedNoteText = noteView.text.toString()
        deletedNotePosition = linearLayoutNotes.indexOfChild(noteView)

        linearLayoutNotes.removeView(noteView)

        if (selectedNote == noteView) {
            selectedNote = null
        }

        Snackbar.make(
            findViewById(android.R.id.content),
            getString(R.string.note_deleted),
            Snackbar.LENGTH_LONG
        ).setAction(getString(R.string.undo)) {
            restoreDeletedNote()
        }.show()
    }

    private fun restoreDeletedNote() {
        deletedNoteText?.let { text ->
            val restoredNoteView = createNoteView(text)

            val insertPosition = if (deletedNotePosition >= 0 && deletedNotePosition <= linearLayoutNotes.childCount) {
                deletedNotePosition
            } else {
                linearLayoutNotes.childCount
            }

            linearLayoutNotes.addView(restoredNoteView, insertPosition)

            Snackbar.make(
                findViewById(android.R.id.content),
                getString(R.string.note_restored),
                Snackbar.LENGTH_SHORT
            ).show()

            deletedNoteText = null
            deletedNotePosition = -1
        }
    }

    private fun toggleTheme() {
        val currentNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        when (currentNightMode) {
            Configuration.UI_MODE_NIGHT_NO -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            }
            Configuration.UI_MODE_NIGHT_YES -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
        }
    }

    private fun updateThemeToggleButton() {
        val currentNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        when (currentNightMode) {
            Configuration.UI_MODE_NIGHT_NO -> {
                buttonThemeToggle.text = "🌙"
            }
            Configuration.UI_MODE_NIGHT_YES -> {
                buttonThemeToggle.text = "☀️"
            }
        }
    }

    private fun saveNotes() {
        val notes = mutableListOf<String>()
        for (i in 0 until linearLayoutNotes.childCount) {
            val child = linearLayoutNotes.getChildAt(i)
            if (child is TextView) {
                notes.add(child.text.toString())
            }
        }

        val editor = sharedPreferences.edit()
        editor.putStringSet(NOTES_KEY, notes.toSet())
        editor.apply()

        Log.d("MainActivity", "Saved ${notes.size} notes")
    }

    private fun restoreSavedNotes() {
        val savedNotes = sharedPreferences.getStringSet(NOTES_KEY, emptySet()) ?: emptySet()

        Log.d("MainActivity", "Restoring ${savedNotes.size} notes")

        for (noteText in savedNotes) {
            if (noteText.isNotEmpty()) {
                val noteView = createNoteView(noteText)
                linearLayoutNotes.addView(noteView)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        saveNotes()
    }
}