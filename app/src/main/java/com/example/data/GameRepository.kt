package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("L'utente deve accedere con Google prima di usare Firestore.")
    }

    fun observePlayerSave(userId: String): Flow<PlayerSave?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID non corrispondente per lettura profilo." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            PlayerSave::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRelics(userId: String): Flow<List<DiscoveredRelic>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID non corrispondente per lettura reliquie." }
        val path = "users/$uid/relics"
        emitAll(
            db.collection("users").document(uid).collection("relics")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DiscoveredRelic::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun savePlayerProgress(
        userId: String,
        save: PlayerSave,
        createNewDocument: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Tentativo di salvataggio su profilo diverso." }
            val safeName = save.displayName.trim().ifBlank { "Coltivatore" }.take(60)
            val safeUpgrades = save.upgrades.entries
                .take(30)
                .associate { (k, v) -> k to v.coerceAtLeast(0L) }
            val docRef = db.collection("users").document(uid)

            if (createNewDocument) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "cash" to save.cash.coerceAtLeast(0.0),
                    "lifetimeEarnings" to save.lifetimeEarnings.coerceAtLeast(0.0),
                    "totalEarningsAllTime" to save.totalEarningsAllTime.coerceAtLeast(0.0),
                    "storedCarrots" to save.storedCarrots.coerceAtLeast(0.0),
                    "storedCrystalRoots" to save.storedCrystalRoots.coerceAtLeast(0.0),
                    "storedBitShards" to save.storedBitShards.coerceAtLeast(0.0),
                    "totalHarvested" to save.totalHarvested.coerceAtLeast(0.0),
                    "quantumCores" to save.quantumCores.coerceAtLeast(0L),
                    "hardForkCount" to save.hardForkCount.coerceAtLeast(0L),
                    "currentBiomeTier" to save.currentBiomeTier.coerceIn(0L, 3L),
                    "bestCombo" to save.bestCombo.coerceAtLeast(0L),
                    "discoveredRelicsCount" to save.discoveredRelicsCount.coerceAtLeast(0L),
                    "autoSellEnabled" to save.autoSellEnabled,
                    "upgrades" to safeUpgrades,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "displayName" to safeName,
                    "cash" to save.cash.coerceAtLeast(0.0),
                    "lifetimeEarnings" to save.lifetimeEarnings.coerceAtLeast(0.0),
                    "totalEarningsAllTime" to save.totalEarningsAllTime.coerceAtLeast(0.0),
                    "storedCarrots" to save.storedCarrots.coerceAtLeast(0.0),
                    "storedCrystalRoots" to save.storedCrystalRoots.coerceAtLeast(0.0),
                    "storedBitShards" to save.storedBitShards.coerceAtLeast(0.0),
                    "totalHarvested" to save.totalHarvested.coerceAtLeast(0.0),
                    "quantumCores" to save.quantumCores.coerceAtLeast(0L),
                    "hardForkCount" to save.hardForkCount.coerceAtLeast(0L),
                    "currentBiomeTier" to save.currentBiomeTier.coerceIn(0L, 3L),
                    "bestCombo" to save.bestCombo.coerceAtLeast(0L),
                    "discoveredRelicsCount" to save.discoveredRelicsCount.coerceAtLeast(0L),
                    "autoSellEnabled" to save.autoSellEnabled,
                    "upgrades" to safeUpgrades,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (createNewDocument) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun saveDiscoveredRelic(userId: String, relic: DiscoveredRelic): Result<Unit> {
        val relicId = relic.relicKey.trim()
        val docPath = "users/$userId/relics/$relicId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Tentativo di salvataggio reliquia su profilo diverso." }
            require(relicId.isNotBlank() && relicId.length <= 64) { "Relic key non valida." }
            val allowedRarities = setOf("RARO", "EPICO", "LEGGENDARIO", "MITICO")
            val safeRarity = if (relic.rarity in allowedRarities) relic.rarity else "RARO"
            val docRef = db.collection("users").document(uid)
                .collection("relics").document(relicId)

            val payload = mapOf(
                "relicKey" to relicId,
                "title" to relic.title.trim().ifBlank { "Reliquia Perduta" }.take(80),
                "rarity" to safeRarity,
                "bonusLabel" to relic.bonusLabel.trim().ifBlank { "+15% Resa" }.take(80),
                "bonusMultiplier" to relic.bonusMultiplier.coerceIn(0.05, 10.0),
                "foundEpoch" to relic.foundEpoch.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
