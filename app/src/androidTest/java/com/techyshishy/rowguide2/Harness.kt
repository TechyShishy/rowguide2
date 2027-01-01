package com.techyshishy.rowguide2

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.techyshishy.rowguide2.data.RowguideServices
import com.techyshishy.rowguide2.model.Row
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

const val PROJECT_ID = "demo-rowguide"
private const val EMULATOR_HOST = "10.0.2.2"

val targetContext: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

val app: RowguideApp get() = targetContext.applicationContext as RowguideApp

/** Tests only ever talk to the local Firebase emulators. */
fun requireEmulatorBuild() = check(BuildConfig.FIREBASE_EMULATOR) {
    "Run instrumented tests with -PfirebaseEmulator=true"
}

fun shell(command: String): String {
    val descriptor = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
    return ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
}

suspend fun <T> Flow<T>.await(timeoutMillis: Long = 30_000, predicate: (T) -> Boolean): T =
    withTimeout(timeoutMillis) { first(predicate) }

/** A Google credential the auth emulator accepts. */
fun fakeIdToken(user: String): String =
    """{"sub":"$user","email":"$user@example.com","email_verified":true}"""

private fun firebaseApp(name: String, port: Int): FirebaseApp {
    FirebaseApp.getApps(targetContext).firstOrNull { it.name == name }?.let { return it }
    val options = FirebaseOptions.Builder()
        .setProjectId(PROJECT_ID)
        .setApplicationId("1:1:android:1")
        .setApiKey("demo-key")
        .setStorageBucket("$PROJECT_ID.appspot.com")
        .build()
    return FirebaseApp.initializeApp(targetContext, options, name).also {
        FirebaseFirestore.getInstance(it).useEmulator(EMULATOR_HOST, port)
        FirebaseAuth.getInstance(it).useEmulator(EMULATOR_HOST, 9099)
        FirebaseStorage.getInstance(it).useEmulator(EMULATOR_HOST, 9199)
    }
}

/**
 * A second copy of the installed app: own local database and Firebase connection.
 * [online] false points Firestore at a closed port, as a device with no network would be.
 */
class Instance(private val name: String, online: Boolean = true) : AutoCloseable {
    private val firebase = firebaseApp(name, if (online) 8080 else 1)
    val services = RowguideServices(targetContext, firebase, "$name.db")

    override fun close() {
        services.close()
        firebase.delete()
    }

    fun reopen(online: Boolean): Instance {
        close()
        return Instance(name, online)
    }
}

fun uniqueName(prefix: String) = "$prefix-${UUID.randomUUID().toString().take(8)}"

/** Writes the documents Bead Manager would write for a signed-in user. */
class BeadManager(user: String) : AutoCloseable {
    private val firebase = firebaseApp(uniqueName("bead-manager"), 8080)
    private val auth = FirebaseAuth.getInstance(firebase)
    val db = FirebaseFirestore.getInstance(firebase)
    val storage = FirebaseStorage.getInstance(firebase)
    val uid: String

    init {
        val credential = GoogleAuthProvider.getCredential(fakeIdToken(user), null)
        uid = kotlinx.coroutines.runBlocking { auth.signInWithCredential(credential).await().user!!.uid }
    }

    private val root get() = db.collection("users_debug").document(uid)

    fun projects() = root.collection("projects")

    suspend fun createProject(id: String, name: String, rows: List<Row>, colors: Map<String, String>) {
        projects().document(id).set(
            mapOf("name" to name, "createdAt" to com.google.firebase.Timestamp.now(), "rowCount" to rows.size, "colorMapping" to colors),
        ).await()
        projects().document(id).collection("grid").document("0").set(
            mapOf(
                "rows" to rows.map { row ->
                    mapOf(
                        "id" to row.id,
                        "steps" to row.steps.map { mapOf("id" to it.id, "count" to it.count, "description" to it.key) },
                    )
                },
            ),
        ).await()
    }

    suspend fun setInventory(code: String, grams: Double) {
        root.collection("inventory").document(code).set(mapOf("quantityGrams" to grams)).await()
    }

    suspend fun addToEveryCollection() {
        for (collection in listOf("orders", "pins", "favorites", "preferences")) {
            root.collection(collection).document("main").set(mapOf("value" to 1)).await()
        }
    }

    suspend fun uploadCover(projectId: String) {
        storage.reference.child("users_debug/$uid/projects/$projectId/cover").putBytes(byteArrayOf(1, 2, 3)).await()
    }

    override fun close() {
        auth.signOut()
        firebase.delete()
    }
}

/** Reads the emulators past the security rules. */
fun adminGet(url: String, post: String? = null): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.setRequestProperty("Authorization", "Bearer owner")
    if (post != null) {
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.outputStream.use { it.write(post.toByteArray()) }
    }
    val stream = if (connection.responseCode < 400) connection.inputStream else connection.errorStream
    return stream.bufferedReader().use { it.readText() }
}

/** Answers the next system file picker with a file holding [bytes]. */
fun stubFilePicker(bytes: ByteArray, block: () -> Unit) {
    val file = File(targetContext.cacheDir, uniqueName("pick")).apply { writeBytes(bytes) }
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val result = Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
    val monitor = instrumentation.addMonitor(
        IntentFilter(Intent.ACTION_OPEN_DOCUMENT).apply { addDataType("*/*") },
        result,
        true,
    )
    try {
        block()
    } finally {
        instrumentation.removeMonitor(monitor)
    }
}
