package neth.iecal.questphone.backed.repositories

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import neth.iecal.questphone.data.CommonQuestInfo
import neth.iecal.questphone.data.QuestDao
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface QuestRepositoryEntryPoint {
    fun questRepository(): QuestRepository
}

@Singleton
class QuestRepository @Inject constructor(
    private val questDao: QuestDao
){
    suspend fun upsertQuest(quest: CommonQuestInfo) {
        if (quest.reward > 50) quest.reward = 50
        if (!neth.iecal.questphone.core.sync.QuestBlockBridge.isApplyingExternal) {
            quest.last_updated = System.currentTimeMillis()
        }
        questDao.upsertQuest(quest)
        neth.iecal.questphone.backed.sync.SyncTrigger.push()
        neth.iecal.questphone.core.sync.AutoMirrorEngine.onLocalQuestMutated(quest.title, deleted = quest.is_destroyed)
    }

    suspend fun upsertAll(quests: List<CommonQuestInfo>) {
        questDao.upsertAll(quests)
    }

    suspend fun deleteAll() {
        questDao.deleteAll()
    }

    suspend fun clearAll() {
        questDao.clearAll()
    }

    suspend fun getQuest(title: String): CommonQuestInfo? {
        return questDao.getQuest(title)
    }

    suspend fun getQuestById(id: String): CommonQuestInfo? {
        return questDao.getQuestById(id)
    }

    fun getAllQuests(): Flow<List<CommonQuestInfo>> {
        return questDao.getAllQuests()
    }

    fun getHardLockedQuests(): Flow<List<CommonQuestInfo>> {
        return questDao.getHardLockQuests()
    }

    fun getUnSyncedQuests(): Flow<List<CommonQuestInfo>> {
        return questDao.getUnSyncedQuests()
    }

    suspend fun updateQuest(quest: CommonQuestInfo) {
        if (quest.reward > 50) quest.reward = 50
        if (!neth.iecal.questphone.core.sync.QuestBlockBridge.isApplyingExternal) {
            quest.last_updated = System.currentTimeMillis()
        }
        questDao.upsertQuest(quest)
        neth.iecal.questphone.core.sync.AutoMirrorEngine.onLocalQuestMutated(quest.title, deleted = quest.is_destroyed)
    }

    suspend fun deleteQuest(quest: CommonQuestInfo) {
        questDao.deleteQuest(quest)
        neth.iecal.questphone.core.sync.AutoMirrorEngine.onLocalQuestMutated(quest.title, deleted = true)
    }

    suspend fun deleteQuestByTitle(title: String) {
        questDao.deleteQuestByTitle(title)
        neth.iecal.questphone.core.sync.AutoMirrorEngine.onLocalQuestMutated(title, deleted = true)
    }

    suspend fun markAsSynced(id: String) {
        questDao.markAsSynced(id)
    }

    suspend fun getRowCount(): Int {
        return questDao.getRowCount()
    }

    suspend fun getAllQuestsAsList(): List<CommonQuestInfo> {
        return questDao.getAllQuestsAsList()
    }
}
