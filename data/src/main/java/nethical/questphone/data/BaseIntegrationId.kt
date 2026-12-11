package nethical.questphone.data

import kotlinx.serialization.Serializable

/**
 * IMPORTANT: Keep values aligned with [neth.iecal.questphone.data.IntegrationId].
 * Unified 6 quest types matching QuestBlock 1:1 (DAILY, WEEKLY, CHALLENGE, ROUTINE, DEEP_FOCUS, ONE_TIME),
 * plus hidden legacy aliases SWIFT_MARK and OPTIONAL_QUEST so existing local DB rows remain readable.
 */
@Serializable
enum class BaseIntegrationId {
    DAILY,
    WEEKLY,
    CHALLENGE,
    ROUTINE,
    DEEP_FOCUS,
    ONE_TIME,
    SWIFT_MARK,
    OPTIONAL_QUEST,
}
