package com.example.calcvault

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class CalculatorActivity : ComponentActivity() {
    private var text by mutableStateOf("")
    private var firstPin: String? = null
    private lateinit var store: Store

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        if (!store.hasPin()) toast("PIN set panna: 4+ numbers type panni = azhuthunga")
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { Screen() } }
    }

    override fun onStop() {
        super.onStop()
        text = ""
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    private fun press(key: String) {
        when (key) {
            "C" -> text = ""
            "⌫" -> text = text.dropLast(1)
            "=" -> equals()
            else -> text = if (text == "Error") key else text + key
        }
    }

    private fun equals() {
        val isPin = text.length >= 4 && text.all { it.isDigit() }
        if (!store.hasPin()) {
            if (!isPin) return toast("Kuraintha 4 numbers venum")
            when (firstPin) {
                null -> { firstPin = text; toast("Athe PIN-a marupadi type panni =") }
                text -> { store.setPin(text); toast("PIN set aachu") }
                else -> { firstPin = null; toast("PIN match aagala, thirumba try pannunga") }
            }
            text = ""
        } else if (isPin && store.checkPin(text)) {
            text = ""
            startActivity(Intent(this, VaultActivity::class.java))
        } else if (text.isNotEmpty()) {
            text = evaluate(text)
        }
    }

    @Composable
    private fun Screen() {
        val rows = listOf(
            listOf("C", "⌫", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf("0", ".", "=")
        )
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.Bottom) {
                Text(
                    text.ifEmpty { "0" }, fontSize = 48.sp, maxLines = 3,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                )
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        row.forEach { key ->
                            val wide = key == "C" || key == "0"
                            Button(
                                onClick = { press(key) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.weight(if (wide) 2f else 1f)
                                    .padding(5.dp).height(72.dp)
                            ) { Text(key, fontSize = 28.sp) }
                        }
                    }
                }
            }
        }
    }
}
