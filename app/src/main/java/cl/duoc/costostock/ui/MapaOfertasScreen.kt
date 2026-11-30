package cl.duoc.costostock.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.preference.PreferenceManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import cl.duoc.costostock.model.LoteOferta
import cl.duoc.costostock.model.RadioBusquedaKm
import cl.duoc.costostock.viewmodel.CatalogoViewModel
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

@Composable
fun MapaOfertasScreen(viewModel: CatalogoViewModel, navController: NavController) {

    val context = LocalContext.current
    // La lista de lotes se actualiza automáticamente al cambiar el radio en el ViewModel
    val lotes by viewModel.lotesVisibles.collectAsState()
    val radioSeleccionado by viewModel.radioSeleccionado.collectAsState()
    var menuExpandido by remember { mutableStateOf(false) }

    var myLocationOverlay by remember { mutableStateOf<MyLocationNewOverlay?>(null) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var loteEnfocado by remember { mutableStateOf<LoteOferta?>(null) }

    LaunchedEffect(Unit) {
        Configuration.getInstance().load(context, PreferenceManager.getDefaultSharedPreferences(context))
        Configuration.getInstance().userAgentValue = context.packageName
    }

    LaunchedEffect(loteEnfocado) {
        loteEnfocado?.let { lote ->
            mapViewRef?.let { map ->
                val geo = GeoPoint(lote.latitudRetiro, lote.longitudRetiro)
                map.controller.animateTo(geo, 16.5, 1000L)
                val marker = map.overlays.filterIsInstance<Marker>().find {
                    it.title == lote.nombreComercio && it.snippet == lote.nombreProducto
                }
                marker?.showInfoWindow()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {

        // --- SECCIÓN 1: Filtro de distancia y Contador ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(10f)
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // NUEVO: Columna para mostrar el título y el contador dinámico de ofertas
            Column {
                Text(
                    text = "Radio de búsqueda:",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "${lotes.size} ofertas encontradas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Box {
                OutlinedButton(onClick = { menuExpandido = true }) {
                    Text(radioSeleccionado.name.replace("_", " "))
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Desplegar opciones"
                    )
                }

                DropdownMenu(
                    expanded = menuExpandido,
                    onDismissRequest = { menuExpandido = false }
                ) {
                    RadioBusquedaKm.entries.forEach { radio ->
                        DropdownMenuItem(
                            text = { Text(radio.name.replace("_", " ")) },
                            onClick = {
                                viewModel.cambiarRadioBusqueda(radio)
                                menuExpandido = false
                            }
                        )
                    }
                }
            }
        }

        // --- SECCIÓN 2: Mapa real de OpenStreetMap ---
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(14.0)

                        mapViewRef = this

                        val locationProvider = GpsMyLocationProvider(ctx)
                        val overlay = MyLocationNewOverlay(locationProvider, this)

                        val myLocationIconDrawable = ContextCompat.getDrawable(context, android.R.drawable.ic_menu_mylocation)
                        if (myLocationIconDrawable != null) {
                            myLocationIconDrawable.setTint(android.graphics.Color.parseColor("#2196F3"))

                            val bitmap = Bitmap.createBitmap(
                                myLocationIconDrawable.intrinsicWidth,
                                myLocationIconDrawable.intrinsicHeight,
                                Bitmap.Config.ARGB_8888
                            )
                            val canvas = Canvas(bitmap)
                            myLocationIconDrawable.setBounds(0, 0, canvas.width, canvas.height)
                            myLocationIconDrawable.draw(canvas)

                            overlay.setPersonIcon(bitmap)
                            overlay.setDirectionArrow(bitmap, bitmap)
                        }

                        overlay.enableMyLocation()
                        myLocationOverlay = overlay

                        val primerLote = lotes.firstOrNull()
                        if (primerLote != null) {
                            controller.setCenter(GeoPoint(primerLote.latitudRetiro, primerLote.longitudRetiro))
                        } else {
                            controller.setCenter(GeoPoint(-33.0150, -71.5400))
                        }
                    }
                },
                update = { mapView ->
                    mapView.overlays.clear()
                    myLocationOverlay?.let { mapView.overlays.add(it) }

                    lotes.forEach { lote ->
                        val marker = Marker(mapView)
                        marker.position = GeoPoint(lote.latitudRetiro, lote.longitudRetiro)
                        marker.title = lote.nombreComercio
                        marker.snippet = lote.nombreProducto

                        val iconDrawable = ContextCompat.getDrawable(context, android.R.drawable.ic_menu_mylocation)
                        if (iconDrawable != null) {
                            iconDrawable.setTint(android.graphics.Color.parseColor("#FF5722"))
                            marker.icon = iconDrawable
                        }

                        marker.setOnMarkerClickListener { m, _ ->
                            if (m.isInfoWindowShown) {
                                navController.navigate("detalle_oferta/${lote.idLote}")
                            } else {
                                m.showInfoWindow()
                            }
                            true
                        }

                        mapView.overlays.add(marker)
                    }
                    mapView.invalidate()
                }
            )
        }

        // --- SECCIÓN 3: Lista inferior de ubicaciones ---
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .zIndex(10f)
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp)
        ) {
            items(lotes) { lote ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { loteEnfocado = lote }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalOffer,
                            contentDescription = "Oferta",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))

                        Column {
                            Text(
                                text = lote.nombreProducto,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = lote.nombreComercio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Oferta: $${lote.precioOfertaFinal}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.DarkGray,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}