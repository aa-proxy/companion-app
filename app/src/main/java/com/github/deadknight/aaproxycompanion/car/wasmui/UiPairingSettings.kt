package com.github.deadknight.aaproxycompanion.car.wasmui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Pair on the phone while parked. No key is put into a template or a log. */
@Composable
fun UiPairingSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var modules by remember { mutableStateOf(emptyList<UiRegistration>()) }
    var selected by remember { mutableStateOf<UiRegistration?>(null) }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Use the same pairing key as the AAP dashboard.") }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(4.dp)) {
        Text("Pair a WASM module to show its controls in Android Auto.")
        Button(enabled = !busy, onClick = { scope.launch {
            busy = true
            try { modules = registrations(); selected = null; password = ""; message = if (modules.isEmpty()) "No paired services available" else "Select a service" }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = "Unable to discover services. Check AAP connection and pairing." }
            finally { busy = false }
        } }) { Text("Discover WASM services") }
        modules.forEach { module ->
            Button(enabled = !busy, onClick = { selected = module; password = ""; message = "Pair ${module.id}" }) { Text(module.id) }
        }
        selected?.let { module ->
            OutlinedTextField(value = password, onValueChange = { if (it.toByteArray().size <= 1024) password = it },
                modifier = Modifier.fillMaxWidth(), label = { Text("Pairing key") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), enabled = !busy)
            Button(enabled = !busy && password.isNotEmpty(), onClick = { scope.launch {
                busy = true
                var session: UiSession? = null
                try {
                    val key = deriveUiKey(password); password = ""
                    session = UiSession(module, key)
                    val desc = UiProtocol.descriptor(session.command("ui:describe"))
                    withContext(Dispatchers.IO) { UiKeys(context).put(module, key) }
                    message = "Paired: ${UiProtocol.text(desc.getString("title"))}. Reopen the AA main menu."
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { message = "Pairing or UI discovery failed. Verify the key and module UI support." }
                finally { try { session?.close() } finally { busy = false } }
            } }) { Text("Pair and enable car UI") }
            Button(enabled = !busy, onClick = {
                UiKeys(context).remove(module); password = ""; message = "Pairing removed from Companion"
            }) { Text("Forget local pairing") }
        }
        Text(message)
    }
}
