package com.gastosph.app.data.repository

import com.gastosph.app.core.common.IoDispatcher
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.data.local.dao.CategoryDao
import com.gastosph.app.data.local.dao.RecurringDao
import com.gastosph.app.data.local.dao.WalletDao
import com.gastosph.app.data.local.entity.RecurringOccurrenceEntity
import com.gastosph.app.data.local.entity.RecurringOccurrenceStatus
import com.gastosph.app.data.local.entity.RecurringScheduleEntity
import com.gastosph.app.data.local.entity.TransactionEntity
import com.gastosph.app.data.mapper.toDomain
import com.gastosph.app.data.mapper.toEntity
import com.gastosph.app.domain.model.OccurrenceStatus
import com.gastosph.app.domain.model.RecurrenceRule
import com.gastosph.app.domain.model.RecurringOccurrence
import com.gastosph.app.domain.model.RecurringSchedule
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.repository.RecurringRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecurringRepositoryImpl @Inject constructor(
    private val recurringDao: RecurringDao,
    private val walletDao: WalletDao,
    private val categoryDao: CategoryDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : RecurringRepository {

    override fun observeSchedules(): Flow<List<RecurringSchedule>> = combine(
        recurringDao.observeAllSchedules(),
        walletDao.observeAllWallets(),
        categoryDao.observeAll(),
    ) { schedules, wallets, categories ->
        val walletNames = wallets.associate { it.id to it.name }
        val categoryNames = categories.associate { it.id to it.name }
        schedules.map { entity ->
            entity.toDomain(
                walletName = walletNames[entity.walletId] ?: "Wallet",
                categoryName = entity.categoryId?.let(categoryNames::get),
            )
        }
    }.flowOn(ioDispatcher)

    override fun observeActionableOccurrences(): Flow<List<RecurringOccurrence>> = combine(
        recurringDao.observeActionableOccurrences(),
        observeSchedules(),
    ) { occurrences, schedules ->
        val scheduleById = schedules.associateBy { it.id }
        occurrences.mapNotNull { occ ->
            val schedule = scheduleById[occ.scheduleId] ?: return@mapNotNull null
            occ.toDomain(schedule)
        }
    }.flowOn(ioDispatcher)

    override suspend fun getEnabledSchedulesSnapshot(): List<RecurringSchedule> =
        withContext(ioDispatcher) {
            recurringDao.getEnabledSchedulesSnapshot().map { entity ->
                val walletName = walletDao.getById(entity.walletId)?.name ?: "Wallet"
                val categoryName = entity.categoryId?.let { categoryDao.getById(it)?.name }
                entity.toDomain(walletName = walletName, categoryName = categoryName)
            }
        }

    override suspend fun getOccurrenceById(occurrenceId: Long): RecurringOccurrence? =
        withContext(ioDispatcher) {
            val occ = recurringDao.getOccurrenceById(occurrenceId) ?: return@withContext null
            val scheduleEntity = recurringDao.getScheduleById(occ.scheduleId) ?: return@withContext null
            val walletName = walletDao.getById(scheduleEntity.walletId)?.name ?: "Wallet"
            val categoryName = scheduleEntity.categoryId?.let { categoryDao.getById(it)?.name }
            occ.toDomain(scheduleEntity.toDomain(walletName, categoryName))
        }

    override suspend fun createSchedule(
        name: String,
        kind: TransactionKind,
        walletId: Long,
        categoryId: Long?,
        amountMinor: Long,
        currency: CurrencyCode,
        rule: RecurrenceRule,
        startDate: LocalDate,
        nextDueAtEpochMillis: Long,
        endDate: LocalDate?,
        timestampMillis: Long,
    ): Long = withContext(ioDispatcher) {
        recurringDao.insertSchedule(
            RecurringScheduleEntity(
                name = name,
                type = kind.toEntity(),
                walletId = walletId,
                categoryId = categoryId,
                amountMinor = amountMinor,
                currencyCode = currency.code,
                recurrenceRule = rule.encode(),
                startDate = startDate,
                nextDueAt = nextDueAtEpochMillis,
                endDate = endDate,
                isEnabled = true,
                createdAt = timestampMillis,
                updatedAt = timestampMillis,
            ),
        )
    }

    override suspend fun updateSchedule(
        scheduleId: Long,
        name: String,
        kind: TransactionKind,
        walletId: Long,
        categoryId: Long?,
        amountMinor: Long,
        currency: CurrencyCode,
        rule: RecurrenceRule,
        startDate: LocalDate,
        nextDueAtEpochMillis: Long,
        endDate: LocalDate?,
        isEnabled: Boolean,
        timestampMillis: Long,
    ) = withContext(ioDispatcher) {
        val existing = recurringDao.getScheduleById(scheduleId)
            ?: throw IllegalArgumentException("Recurring schedule $scheduleId not found")
        recurringDao.updateSchedule(
            existing.copy(
                name = name,
                type = kind.toEntity(),
                walletId = walletId,
                categoryId = categoryId,
                amountMinor = amountMinor,
                currencyCode = currency.code,
                recurrenceRule = rule.encode(),
                startDate = startDate,
                nextDueAt = nextDueAtEpochMillis,
                endDate = endDate,
                isEnabled = isEnabled,
                updatedAt = timestampMillis,
            ),
        )
    }

    override suspend fun setScheduleEnabled(
        scheduleId: Long,
        isEnabled: Boolean,
        timestampMillis: Long,
    ) = withContext(ioDispatcher) {
        recurringDao.setScheduleEnabled(scheduleId, isEnabled, timestampMillis)
    }

    override suspend fun advanceScheduleNextDue(
        scheduleId: Long,
        nextDueAtEpochMillis: Long,
        stillEnabled: Boolean,
        timestampMillis: Long,
    ) = withContext(ioDispatcher) {
        recurringDao.advanceScheduleNextDue(
            scheduleId = scheduleId,
            nextDueAt = nextDueAtEpochMillis,
            stillEnabled = stillEnabled,
            updatedAt = timestampMillis,
        )
    }

    override suspend fun insertPendingOccurrenceIfMissing(
        scheduleId: Long,
        dueAtEpochMillis: Long,
        timestampMillis: Long,
    ): Boolean = withContext(ioDispatcher) {
        recurringDao.insertOccurrenceIgnore(
            RecurringOccurrenceEntity(
                scheduleId = scheduleId,
                dueAt = dueAtEpochMillis,
                status = RecurringOccurrenceStatus.PENDING,
                createdAt = timestampMillis,
                updatedAt = timestampMillis,
            ),
        ) != -1L
    }

    override suspend fun confirmOccurrenceAtomically(
        occurrenceId: Long,
        walletId: Long,
        categoryId: Long?,
        kind: TransactionKind,
        amountMinor: Long,
        currency: CurrencyCode,
        description: String,
        occurredAtEpochMillis: Long,
        confirmedAtEpochMillis: Long,
    ): Long = withContext(ioDispatcher) {
        val txn = TransactionEntity(
            walletId = walletId,
            categoryId = categoryId,
            type = kind.toEntity(),
            amountMinor = amountMinor,
            currencyCode = currency.code,
            description = description,
            occurredAt = occurredAtEpochMillis,
            createdAt = confirmedAtEpochMillis,
            updatedAt = confirmedAtEpochMillis,
            isTrashed = false,
            trashedAt = null,
        )
        recurringDao.confirmOccurrenceAtomically(
            occurrenceId = occurrenceId,
            transaction = txn,
            confirmedAt = confirmedAtEpochMillis,
        )
    }

    override suspend fun updateNonConfirmedStatus(
        occurrenceId: Long,
        status: OccurrenceStatus,
        updatedAtEpochMillis: Long,
    ) = withContext(ioDispatcher) {
        recurringDao.updateNonConfirmedStatus(occurrenceId, status.toEntity(), updatedAtEpochMillis)
        Unit
    }

    override suspend fun postponeOccurrence(
        occurrenceId: Long,
        newDueAtEpochMillis: Long,
        updatedAtEpochMillis: Long,
    ) = withContext(ioDispatcher) {
        recurringDao.postponeOccurrence(occurrenceId, newDueAtEpochMillis, updatedAtEpochMillis)
        Unit
    }
}
