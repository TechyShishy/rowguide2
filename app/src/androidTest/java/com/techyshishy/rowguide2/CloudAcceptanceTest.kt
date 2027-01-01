package com.techyshishy.rowguide2

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.techyshishy.rowguide2.data.ProjectSource
import com.techyshishy.rowguide2.fixtures.Fixtures
import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.ProgressState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Cases against the Firebase emulators, each user and device fresh per test. */
@RunWith(AndroidJUnit4::class)
class CloudAcceptanceTest {
    private val user = uniqueName("user")

    @Before
    fun emulatorOnly() = requireEmulatorBuild()

    private suspend fun signedIn(name: String = uniqueName("device")): Instance =
        Instance(name).also { it.services.account.signInWithGoogleIdToken(fakeIdToken(user)) }

    private suspend fun BeadManager.sample(id: String = "p1") =
        createProject(id, "From Bead Manager", Fixtures.sampleRows, Fixtures.sampleColors)

    private suspend fun Instance.cloudProject() =
        services.projects.projects().await { list -> list.any { it.source == ProjectSource.BEAD_MANAGER } }
            .single { it.source == ProjectSource.BEAD_MANAGER }

    private fun at(row: Int, step: Int) = ProgressState(Position(row, step), combine = false)

    private suspend fun assertRefused(change: suspend () -> Unit) {
        try {
            change()
        } catch (expected: UnsupportedOperationException) {
            return
        }
        fail("a Bead Manager project was changed")
    }

    @Test
    fun case13_beadManagerProjectIsReadOnlyAndItsProgressMovesBetweenDevices() = runBlocking {
        BeadManager(user).use { beadManager ->
            beadManager.sample()
            val tablet = signedIn()
            val phone = signedIn()
            val id = tablet.cloudProject().id
            assertEquals(id, phone.cloudProject().id)

            assertRefused { tablet.services.projects.rename(id, "Other") }
            assertRefused { tablet.services.projects.delete(id) }
            assertRefused { tablet.services.projects.setColor(id, "A", "DB0009") }

            tablet.services.projects.saveProgress(id, at(2, 1))
            assertEquals(Position(2, 1), phone.services.projects.progress(id).await { it.position == Position(2, 1) }.position)

            tablet.services.projects.import(Fixtures.sampleRgp("Local only"))
            delay(3_000)
            assertEquals(listOf("p1"), beadManager.projects().get().await().documents.map { it.id })
            tablet.close()
            phone.close()
        }
    }

    @Test
    fun case14_offlineChangeBehindANewerPositionPrompts() = runBlocking {
        BeadManager(user).use { beadManager ->
            beadManager.sample()
            var tablet = signedIn()
            val phone = signedIn()
            val id = tablet.cloudProject().id
            phone.cloudProject()
            tablet.services.projects.saveProgress(id, at(0, 1))
            phone.services.projects.progress(id).await { it.position == Position(0, 1) }

            tablet = tablet.reopen(online = false)
            tablet.services.projects.saveProgress(id, at(1, 0))
            phone.services.projects.saveProgress(id, at(3, 0))
            delay(3_000)

            tablet = tablet.reopen(online = true)
            val conflict = tablet.services.projects.conflict(id).await { it != null }!!
            assertEquals(Position(1, 0), conflict.thisDevice.position)
            assertEquals(Position(3, 0), conflict.otherDevice.position)
            assertEquals(Position(3, 0), phone.services.projects.progress(id).first().position)

            tablet.services.projects.resolveConflict(id, keepThisDevice = true)
            phone.services.projects.progress(id).await { it.position == Position(1, 0) }
            tablet.close()
            phone.close()
        }
    }

    @Test
    fun case14_offlineChangeThatMovesForwardAppliesSilently() = runBlocking {
        BeadManager(user).use { beadManager ->
            beadManager.sample()
            var tablet = signedIn()
            val phone = signedIn()
            val id = tablet.cloudProject().id
            phone.cloudProject()
            tablet.services.projects.saveProgress(id, at(0, 1))
            phone.services.projects.progress(id).await { it.position == Position(0, 1) }

            tablet = tablet.reopen(online = false)
            tablet.services.projects.saveProgress(id, at(2, 0))
            tablet = tablet.reopen(online = true)

            phone.services.projects.progress(id).await { it.position == Position(2, 0) }
            assertEquals(null, tablet.services.projects.conflict(id).first())
            tablet.close()
            phone.close()
        }
    }

    @Test
    fun case15_inventoryIsReadAndNeverWritten() = runBlocking {
        BeadManager(user).use { beadManager ->
            beadManager.sample()
            beadManager.setInventory("DB0001", 2.5)
            val tablet = signedIn()
            val id = tablet.cloudProject().id
            assertEquals(mapOf("DB0001" to 2.5), tablet.services.inventory.await { it.isNotEmpty() })
            tablet.services.projects.saveProgress(id, at(1, 0))
            delay(3_000)
            val url = "http://10.0.2.2:8080/v1/projects/$PROJECT_ID/databases/(default)/documents/users_debug/${beadManager.uid}/inventory"
            val documents = org.json.JSONObject(adminGet(url)).getJSONArray("documents")
            assertEquals(1, documents.length())
            val document = documents.getJSONObject(0)
            assertEquals(document.getString("createTime"), document.getString("updateTime"))
            tablet.close()
        }
    }

    @Test
    fun case16_deletingTheAccountLeavesNothingButLocalProjects() = runBlocking {
        BeadManager(user).use { beadManager ->
            beadManager.sample()
            beadManager.setInventory("DB0001", 1.0)
            beadManager.addToEveryCollection()
            beadManager.uploadCover("p1")
            val uid = beadManager.uid
            val tablet = signedIn()
            val id = tablet.cloudProject().id
            tablet.services.projects.saveProgress(id, at(1, 0))
            val local = tablet.services.projects.import(Fixtures.sampleRgp("Mine"))
            delay(3_000)

            tablet.services.account.deleteAccount(fakeIdToken(user))

            val documents = "http://10.0.2.2:8080/v1/projects/$PROJECT_ID/databases/(default)/documents/users_debug/$uid"
            assertEquals("{}", adminGet("$documents:listCollectionIds", post = "{}").filterNot { it.isWhitespace() })
            val files = adminGet("http://10.0.2.2:9199/v0/b/$PROJECT_ID.appspot.com/o?prefix=users_debug%2F$uid")
            assertTrue(files, "cover" !in files)
            BeadManager(user).use { again -> assertNotEquals(uid, again.uid) }
            assertEquals(listOf(local), tablet.services.projects.projects().first().map { it.id })
            tablet.close()
        }
    }
}
