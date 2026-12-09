package nl.carroautomotive.launcher.bridge

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors
import nl.carroautomotive.launcher.ui.theme.CarroTheme

/** 'Carro Bridge': start de wifi-server zodat je vanaf de pc-browser de tablet kunt bekijken/besturen. */
class BridgeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CarroTheme { Screen() } }
    }

    @Composable
    private fun Screen() {
        var running by remember { mutableStateOf(BridgeService.server?.running == true) }
        val pin = remember { BridgeService.server?.pin ?: (1000 + (System.nanoTime() % 9000).toInt()).toString() }
        val ip = BridgeService.wifiIp(this) ?: "geen wifi"
        Box(Modifier.fillMaxSize().background(CarroColors.Black), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(40.dp)) {
                Text("CARRO BRIDGE", style = Carro.type.caption, color = CarroColors.RedOnDark)
                Spacer(Modifier.height(10.dp))
                Text(if (running) "Server actief" else "Server uit", style = Carro.type.headline, color = CarroColors.Text)
                Spacer(Modifier.height(24.dp))
                if (running) {
                    Text("Open op je pc in de browser:", style = Carro.type.body, color = CarroColors.TextDim)
                    Spacer(Modifier.height(8.dp))
                    Text("http://$ip:8080", style = Carro.type.clock.copy(fontSize = 34.sp), color = CarroColors.Text, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    Text("Pincode: $pin", style = Carro.type.title, color = CarroColors.RedOnDark)
                    Spacer(Modifier.height(6.dp))
                    Text("Pc en tablet op hetzelfde wifi-netwerk.", style = Carro.type.label, color = CarroColors.TextMuted)
                } else {
                    Text("Start de server en open daarna het adres op je pc.", style = Carro.type.body, color = CarroColors.TextDim, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(32.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(100.dp)).background(CarroColors.redGradient)
                        .pressable { toggle(running, pin) { running = it } }.padding(horizontal = 40.dp, vertical = 18.dp),
                ) { Text(if (running) "Server stoppen" else "Server starten", style = Carro.type.label, color = Color.White) }
            }
        }
    }

    private fun toggle(running: Boolean, pin: String, set: (Boolean) -> Unit) {
        val i = Intent(this, BridgeService::class.java).putExtra(BridgeService.EXTRA_PIN, pin)
        if (running) { stopService(i); set(false) }
        else { ContextCompat.startForegroundService(this, i); set(true) }
    }
}
