@file:OptIn(ExperimentalMaterial3Api::class)

package rs.majstor.parkiranje.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import rs.majstor.parkiranje.data.Cities
import rs.majstor.parkiranje.data.City
import rs.majstor.parkiranje.data.stripSerbianDiacritics
import rs.majstor.parkiranje.location.LocationHelper

@Composable
fun CityPickerSheet(userLatLng: Pair<Double, Double>?, onDismiss: () -> Unit, onPick: (City) -> Unit) {
    var query by remember { mutableStateOf("") }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val norm = { s: String -> s.stripSerbianDiacritics().lowercase() }
    val list = remember(query, userLatLng) {
        val withDist = Cities.all.map { c ->
            c to userLatLng?.let { LocationHelper.distanceKm(it.first, it.second, c.lat, c.lng) }
        }.filter { query.isBlank() || norm(it.first.name).contains(norm(query.trim())) }
        if (userLatLng != null) withDist.sortedBy { it.second } else withDist.sortedBy { it.first.name }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("Izaberite grad", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                placeholder = { Text("Pretraga") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            )
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            items(list, key = { it.first.id }) { (city, km) ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(city) }.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(city.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            city.zones.joinToString(" · ") { "${it.name} ${it.sms}" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    if (km != null) Text("${km.toInt()} km", style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
            }
        }
    }
}
