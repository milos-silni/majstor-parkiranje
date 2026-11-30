@file:OptIn(ExperimentalMaterial3Api::class)

package rs.majstor.parkiranje.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import rs.majstor.parkiranje.data.AppStore
import rs.majstor.parkiranje.data.Plate

@Composable
fun PlatesScreen(onBack: () -> Unit, startWithEditor: Boolean) {
    val plates by AppStore.plates.collectAsStateWithLifecycle()
    val activeId by AppStore.activePlateId.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Plate?>(if (startWithEditor) newPlate() else null) }
    var deleting by remember { mutableStateOf<Plate?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Moje tablice") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Nazad") } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { editing = newPlate() }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Nova tablica") })
        },
    ) { padding ->
        if (plates.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Još nema sačuvanih tablica.", style = MaterialTheme.typography.titleMedium)
            }
        }
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(plates, key = { it.id }) { p ->
                Card(
                    onClick = { AppStore.setActivePlate(p.id) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        LicensePlate(p.area, p.number, p.letters, Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = p.id == activeId, onClick = { AppStore.setActivePlate(p.id) })
                            Text(p.label.ifBlank { p.display }, Modifier.weight(1f))
                            IconButton(onClick = { editing = p }) { Icon(Icons.Filled.Edit, "Izmeni") }
                            IconButton(onClick = { deleting = p }) { Icon(Icons.Filled.Delete, "Obriši") }
                        }
                    }
                }
            }
        }
    }

    editing?.let { plate ->
        PlateEditorDialog(
            plate,
            onDismiss = { editing = null; if (startWithEditor && plates.isEmpty()) onBack() },
            onSave = { AppStore.savePlate(it); editing = null; if (startWithEditor) onBack() },
        )
    }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Obrisati tablicu?") },
            text = { Text(p.display) },
            confirmButton = { TextButton(onClick = { AppStore.deletePlate(p.id); deleting = null }) { Text("Obriši") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Otkaži") } },
        )
    }
}

private fun newPlate() = Plate(id = AppStore.newId(), area = "", number = "", letters = "")

private val letterRegex = Regex("[A-ZČĆŠŽĐ]")

private fun lettersOnly(s: String, max: Int) = s.uppercase().filter { letterRegex.matches(it.toString()) }.take(max)

@Composable
fun PlateEditorDialog(initial: Plate, onDismiss: () -> Unit, onSave: (Plate) -> Unit) {
    var area by remember { mutableStateOf(initial.area) }
    var number by remember { mutableStateOf(initial.number) }
    var letters by remember { mutableStateOf(initial.letters) }
    var label by remember { mutableStateOf(initial.label) }
    val valid = area.length == 2 && number.length in 3..5 && letters.length == 2

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.area.isBlank()) "Nova tablica" else "Izmena tablice") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LicensePlate(area, number, letters, Modifier.fillMaxWidth(), faded = !valid && area.isEmpty())
                Row {
                    OutlinedTextField(
                        value = area, onValueChange = { area = lettersOnly(it, 2) },
                        label = { Text("Mesto") }, placeholder = { Text("BG") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = number, onValueChange = { v -> number = v.filter { it.isDigit() }.take(5) },
                        label = { Text("Broj") }, placeholder = { Text("123") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1.3f),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = letters, onValueChange = { letters = lettersOnly(it, 2) },
                        label = { Text("Slova") }, placeholder = { Text("AB") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = label, onValueChange = { label = it.take(24) },
                    label = { Text("Naziv (opciono)") }, placeholder = { Text("npr. Golf") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(enabled = valid, onClick = {
                onSave(initial.copy(area = area, number = number, letters = letters, label = label.trim()))
            }) { Text("Sačuvaj") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Otkaži") } },
    )
}
