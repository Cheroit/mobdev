package cheroit.lab1

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private companion object {
        const val KEY_CURRENT_INPUT = "current_input"
        const val KEY_STORED_VALUE = "stored_value"
        const val KEY_HAS_STORED_VALUE = "has_stored_value"
        const val KEY_PENDING_OPERATION = "pending_operation"
        const val KEY_REPLACE_INPUT = "replace_input"
    }

    private lateinit var displayTextView: TextView

    private var currentInput = "0"
    private var storedValue: Double? = null
    private var pendingOperation: String? = null
    private var replaceInput = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        displayTextView = findViewById(R.id.displayTextView)

        restoreState(savedInstanceState)
        bindButtons()
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_CURRENT_INPUT, currentInput)
        outState.putBoolean(KEY_HAS_STORED_VALUE, storedValue != null)
        if (storedValue != null) {
            outState.putDouble(KEY_STORED_VALUE, storedValue ?: 0.0)
        }
        outState.putString(KEY_PENDING_OPERATION, pendingOperation)
        outState.putBoolean(KEY_REPLACE_INPUT, replaceInput)
    }

    private fun restoreState(savedInstanceState: Bundle?) {
        if (savedInstanceState == null) {
            return
        }

        currentInput = savedInstanceState.getString(KEY_CURRENT_INPUT, "0")
        storedValue = if (savedInstanceState.getBoolean(KEY_HAS_STORED_VALUE, false)) {
            savedInstanceState.getDouble(KEY_STORED_VALUE)
        } else {
            null
        }
        pendingOperation = savedInstanceState.getString(KEY_PENDING_OPERATION)
        replaceInput = savedInstanceState.getBoolean(KEY_REPLACE_INPUT, false)
    }

    private fun bindButtons() {
        bindDigitButton(R.id.button0, "0")
        bindDigitButton(R.id.button1, "1")
        bindDigitButton(R.id.button2, "2")
        bindDigitButton(R.id.button3, "3")
        bindDigitButton(R.id.button4, "4")
        bindDigitButton(R.id.button5, "5")
        bindDigitButton(R.id.button6, "6")
        bindDigitButton(R.id.button7, "7")
        bindDigitButton(R.id.button8, "8")
        bindDigitButton(R.id.button9, "9")

        findViewById<Button>(R.id.buttonDot).setOnClickListener {
            appendDot()
        }

        findViewById<Button>(R.id.buttonClear).setOnClickListener {
            clearCalculator()
        }

        findViewById<Button>(R.id.buttonAdd).setOnClickListener {
            onOperationClick("+")
        }

        findViewById<Button>(R.id.buttonSubtract).setOnClickListener {
            onOperationClick("-")
        }

        findViewById<Button>(R.id.buttonMultiply).setOnClickListener {
            onOperationClick("*")
        }

        findViewById<Button>(R.id.buttonDivide).setOnClickListener {
            onOperationClick("/")
        }

        findViewById<Button>(R.id.buttonEquals).setOnClickListener {
            calculateResult()
        }
    }

    private fun bindDigitButton(buttonId: Int, digit: String) {
        findViewById<Button>(buttonId).setOnClickListener {
            currentInput = when {
                replaceInput -> digit
                currentInput == "0" -> digit
                else -> currentInput + digit
            }
            replaceInput = false
            render()
        }
    }

    private fun appendDot() {
        if (replaceInput) {
            currentInput = "0."
            replaceInput = false
            render()
            return
        }

        if (!currentInput.contains(".")) {
            currentInput += "."
            render()
        }
    }

    private fun onOperationClick(operation: String) {
        val currentValue = currentInput.toDouble()

        storedValue = if (storedValue == null) {
            currentValue
        } else if (pendingOperation != null && !replaceInput) {
            performOperation(storedValue ?: 0.0, currentValue, pendingOperation ?: "+")
        } else {
            storedValue
        }

        currentInput = formatValue(storedValue ?: currentValue)
        pendingOperation = operation
        replaceInput = true
        render()
    }

    private fun calculateResult() {
        val firstValue = storedValue
        val operation = pendingOperation

        if (firstValue == null || operation == null || replaceInput) {
            render()
            return
        }

        val result = performOperation(firstValue, currentInput.toDouble(), operation)
        currentInput = formatValue(result)
        storedValue = null
        pendingOperation = null
        replaceInput = true
        render()
    }

    private fun performOperation(firstValue: Double, secondValue: Double, operation: String): Double {
        return when (operation) {
            "+" -> firstValue + secondValue
            "-" -> firstValue - secondValue
            "*" -> firstValue * secondValue
            "/" -> firstValue / secondValue
            else -> secondValue
        }
    }

    private fun clearCalculator() {
        currentInput = "0"
        storedValue = null
        pendingOperation = null
        replaceInput = false
        render()
    }

    private fun formatValue(value: Double): String {
        val longValue = value.toLong()
        return if (value == longValue.toDouble()) {
            longValue.toString()
        } else {
            value.toString()
        }
    }

    private fun render() {
        displayTextView.text = currentInput
    }
}
