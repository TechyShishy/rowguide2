package com.techyshishy.rowguide2.data.cloud

import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageReference
import com.techyshishy.rowguide2.BuildConfig
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

private const val TAG = "RowguideCloud"

/** The Firebase paths Rowguide shares with Bead Manager. */
class Cloud(firebaseApp: FirebaseApp) {
    private val auth = FirebaseAuth.getInstance(firebaseApp)
    val db = FirebaseFirestore.getInstance(firebaseApp)
    private val storage by lazy { FirebaseStorage.getInstance(firebaseApp) }

    private val usersRoot = if (BuildConfig.DEBUG) "users_debug" else "users"

    val currentUserId: String? get() = auth.currentUser?.uid

    fun userIds(): Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    private fun user(uid: String): DocumentReference = db.collection(usersRoot).document(uid)

    private fun projects(uid: String): CollectionReference = user(uid).collection("projects")

    fun project(uid: String, id: String): DocumentReference = projects(uid).document(id)

    fun progress(uid: String, id: String): DocumentReference = project(uid, id).collection("progress").document("current")

    fun projectList(uid: String): Flow<QuerySnapshot> = snapshots(projects(uid))

    fun grid(uid: String, id: String): Flow<QuerySnapshot> = snapshots(project(uid, id).collection("grid"))

    fun inventory(uid: String): Flow<QuerySnapshot> = snapshots(user(uid).collection("inventory"))

    fun progressChanges(uid: String, id: String): Flow<DocumentSnapshot> = callbackFlow {
        // Metadata changes report the return of a connection even when nothing else changed.
        val registration = progress(uid, id).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) Log.w(TAG, "progress listener", error)
            if (snapshot != null) trySend(snapshot)
        }
        awaitClose { registration.remove() }
    }

    private fun snapshots(collection: CollectionReference): Flow<QuerySnapshot> = callbackFlow {
        val registration = collection.addSnapshotListener { snapshot, error ->
            if (error != null) Log.w(TAG, "listener on ${collection.path}", error)
            if (snapshot != null) trySend(snapshot)
        }
        awaitClose { registration.remove() }
    }

    suspend fun signIn(idToken: String) {
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
    }

    fun signOut() = auth.signOut()

    suspend fun reauthenticate(idToken: String) {
        val user = checkNotNull(auth.currentUser) { "Not signed in." }
        user.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)).await()
    }

    /** Everything stored for [uid], then the sign-in itself. Reads the server, so needs a connection. */
    suspend fun deleteAccount(uid: String) {
        for (project in projects(uid).get(Source.SERVER).await()) {
            delete(project.reference.collection("grid"))
            delete(project.reference.collection("progress"))
            project.reference.delete().await()
        }
        for (name in listOf("inventory", "orders", "pins", "favorites", "preferences")) {
            delete(user(uid).collection(name))
        }
        delete(storage.reference.child("$usersRoot/$uid"))
        checkNotNull(auth.currentUser).delete().await()
    }

    private suspend fun delete(collection: CollectionReference) {
        for (chunk in collection.get(Source.SERVER).await().documents.chunked(400)) {
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
    }

    private suspend fun delete(folder: StorageReference) {
        val contents = folder.listAll().await()
        contents.items.forEach { it.delete().await() }
        contents.prefixes.forEach { delete(it) }
    }
}
