package com.example.cronometrotreinomobile

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createNotificationChannel()

        setContent {
            // Mantém a tela ligada
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF0227F8),
                    onPrimary = Color.Black,
                    background = Color(0xFF121212),
                    surface = Color(0xFF1E1E1E)
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppLogic(context = this)
                }
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Series Count"
            val descriptionText = "Monitora as séries e descansos"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel("TREINO_CHANNEL", name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}

enum class AppState { CONFIG, EXERCITANDO, DESCANSANDO, FINISHED }

@Composable
fun AppLogic(context: Context) {
    // Configurações
    var numSeries by remember { mutableIntStateOf(3) }
    var minutos by remember { mutableIntStateOf(1) }
    var segundos by remember { mutableIntStateOf(0) }

    // Estado
    var serieAtual by remember { mutableIntStateOf(1) }
    var tempoTotalSegundos by remember { mutableLongStateOf(60L) }
    var tempoRestante by remember { mutableLongStateOf(0L) }
    var estadoAtual by remember { mutableStateOf(AppState.CONFIG) }

    // Timer Nativo
    var timer: CountDownTimer? by remember { mutableStateOf(null) }

    // Função que decide para onde ir (Próxima série ou Fim)
    fun avancarParaProximaSerie() {
        if (serieAtual < numSeries) {
            serieAtual++
            estadoAtual = AppState.EXERCITANDO
        } else {
            estadoAtual = AppState.FINISHED
        }
    }

    // Função de Vibrar e Notificar
    fun alarmeFimDescanso() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val pattern = longArrayOf(0, 800, 200, 800, 200, 800)
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))

        val builder = NotificationCompat.Builder(context, "TREINO_CHANNEL")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Descanso Finalizado!")
            .setContentText("Faça o exercício!")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(1, builder.build())
    }

    // Função para iniciar o timer
    fun iniciarDescanso() {
        timer?.cancel()
        timer = object : CountDownTimer(tempoTotalSegundos * 1000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                tempoRestante = millisUntilFinished / 1000
            }

            override fun onFinish() {
                tempoRestante = 0
                alarmeFimDescanso()
                avancarParaProximaSerie() // Avança automaticamente quando acaba
            }
        }.start()
        estadoAtual = AppState.DESCANSANDO
    }

    // CORREÇÃO AQUI: Função para PULAR o descanso manualmente
    fun pularDescanso() {
        timer?.cancel()
        avancarParaProximaSerie() // Avança imediatamente ao clicar
    }

    // Layout
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (estadoAtual) {
            AppState.CONFIG -> {
                Text("Configurar Treino", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Spacer(modifier = Modifier.height(32.dp))
                ConfigRow("Séries", numSeries) { if (it >= 1) numSeries = it }
                ConfigRow("Minutos", minutos) { if (it >= 0) minutos = it }
                ConfigRow("Segundos", segundos, step = 10) { if (it in 0..50) segundos = it }
                Spacer(modifier = Modifier.height(48.dp))
                Button(
                    onClick = {
                        val total = (minutos * 60) + segundos
                        tempoTotalSegundos = if (total > 0) total.toLong() else 10L
                        serieAtual = 1
                        estadoAtual = AppState.EXERCITANDO
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, null)
                    Text("INICIAR TREINO")
                }
            }

            AppState.EXERCITANDO -> {
                Text("SÉRIE $serieAtual / $numSeries", style = MaterialTheme.typography.headlineSmall, color = Color.Gray)
                Spacer(modifier = Modifier.height(32.dp))
                Text("Faça o exercício!", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(modifier = Modifier.height(64.dp))
                Button(
                    onClick = {
                        tempoRestante = tempoTotalSegundos
                        iniciarDescanso()
                    },
                    modifier = Modifier.fillMaxWidth().height(80.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("DESCANSAR", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                }
            }

            AppState.DESCANSANDO -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(300.dp)) {
                    CircularProgressIndicator(
                        progress = { if (tempoTotalSegundos > 0) tempoRestante.toFloat() / tempoTotalSegundos.toFloat() else 0f },
                        modifier = Modifier.fillMaxSize(),
                        strokeWidth = 12.dp,
                    )
                    Text(
                        text = formatTime(tempoRestante),
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(48.dp))

                // Botão corrigido
                OutlinedButton(
                    onClick = { pularDescanso() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Pular Descanso")
                }
            }

            AppState.FINISHED -> {
                Text("Treino Concluído!", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(32.dp))
                Button(
                    onClick = { estadoAtual = AppState.CONFIG },
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    Icon(Icons.Default.Refresh, null)
                    Text("NOVO TREINO")
                }
            }
        }
    }
}

@Composable
fun ConfigRow(label: String, value: Int, step: Int = 1, onValueChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.titleLarge, color = Color.White)
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledIconButton(onClick = { onValueChange(value - step) }) { Icon(Icons.Default.Remove, "-") }
            Text(if(label == "Segundos") "${value}s" else "$value", modifier = Modifier.width(80.dp), textAlign = TextAlign.Center, color = Color.White)
            FilledIconButton(onClick = { onValueChange(value + step) }) { Icon(Icons.Default.Add, "+") }
        }
    }
}

fun formatTime(seconds: Long): String {
    val m = seconds / 60
    val s = seconds % 60
    return "%02d:%02d".format(m, s)
}