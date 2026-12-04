package org.visionmachine.agriclinic

import android.content.Context

/**
 * Explicit typed user organ selection for tomato photos.
 * Guardrail: The specialized tomato leaf route (tomato_leaf_seed2026) is ONLY enabled when
 * crop == "tomato" AND the user explicitly selects PhotoOrgan.LEAF.
 */
enum class PhotoOrgan(
    val id: String,
    val labelKo: String,
    val descriptionKo: String,
) {
    UNSPECIFIED(
        id = "unspecified",
        labelKo = "부위 미지정",
        descriptionKo = "부위를 따로 고르지 않고 8종 기본(균형) 방식으로 확인해요.",
    ),
    LEAF(
        id = "leaf",
        labelKo = "토마토 잎",
        descriptionKo = "토마토 잎 사진으로 직접 선택했을 때만 잎 전용 확인 경로를 열 수 있어요.",
    ),
    FRUIT(
        id = "fruit",
        labelKo = "토마토 열매",
        descriptionKo = "토마토 열매 사진은 8종 기본(균형) 방식으로 확인하고 잎 전용 경로에는 넣지 않아요.",
    );

    companion object {
        fun fromId(id: String?): PhotoOrgan =
            entries.firstOrNull { it.id == id } ?: UNSPECIFIED
    }
}

/**
 * On-device photo analysis modes in private laboratory build 0.7.8-lab40.
 *
 * Guardrails:
 *  - DEFAULT_SCHOOL_BALANCED (school source/resolution-balanced B0 seed42 from r38/school_candidate)
 *    is ALWAYS the manifest-qualified default 8-crop mode.
 *  - TOMATO_LEAF_SEED2026 (fixed school-val-best seed2026 from r35/leaves) is a SEPARATE verified
 *    specialist route gated strictly by crop == "tomato" and explicit typed organ == PhotoOrgan.LEAF.
 *    It is NEVER auto-promoted to global 8-crop default.
 *  - LIGHTWEIGHT_QAT remains strictly opt-in experimental (legacy 0.7.7 QAT).
 */
enum class LocalModelMode(
    val id: String,
    val shortLabelKo: String,
    val fullLabelKo: String,
    val plainDescriptionKo: String,
    val recordBadgeKo: String,
    val isExperimental: Boolean,
    val isGlobalSelectable: Boolean = true,
    val requiredCrop: String? = null,
    val requiredOrgan: PhotoOrgan? = null,
) {
    DEFAULT_SCHOOL_BALANCED(
        id = "default_school_balanced",
        shortLabelKo = "기본(균형)",
        fullLabelKo = "기본 사진 분석(균형)",
        plainDescriptionKo = "촬영 조건을 균형 있게 맞춘 기본 8종 분석 방식이에요. 앱을 열면 기본으로 선택돼요.",
        recordBadgeKo = "기본(균형) 분석",
        isExperimental = false,
        isGlobalSelectable = true,
    ),
    TOMATO_LEAF_SEED2026(
        id = "tomato_leaf_seed2026",
        shortLabelKo = "토마토 잎(전용)",
        fullLabelKo = "토마토 잎 전용 확인",
        plainDescriptionKo = "토마토 잎을 직접 선택했을 때만 따로 확인하는 전용 경로예요. 기존 8종 기본 기록은 그대로 보존해요.",
        recordBadgeKo = "토마토 잎 전용",
        isExperimental = true,
        isGlobalSelectable = false,
        requiredCrop = "tomato",
        requiredOrgan = PhotoOrgan.LEAF,
    ),
    LIGHTWEIGHT_QAT(
        id = "lightweight_qat_int8",
        shortLabelKo = "경량(시험)",
        fullLabelKo = "경량 사진 분석(시험)",
        plainDescriptionKo = "기기 부담을 줄여 시험해 보는 가벼운 방식이에요. 기존 기록은 그대로 두고 새로 확인하는 사진부터 적용해요.",
        recordBadgeKo = "경량(시험) 분석",
        isExperimental = true,
        isGlobalSelectable = true,
    );

    companion object {
        val DEFAULT_FP16: LocalModelMode get() = DEFAULT_SCHOOL_BALANCED

        fun userSelectableGlobalModes(): List<LocalModelMode> =
            entries.filter { it.isGlobalSelectable }

        fun fromId(id: String?): LocalModelMode =
            entries.firstOrNull { it.id == id } ?: DEFAULT_SCHOOL_BALANCED
    }
}

class LocalModelSettings(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun get(): LocalModelMode {
        val stored = LocalModelMode.fromId(prefs.getString(KEY_MODE, LocalModelMode.DEFAULT_SCHOOL_BALANCED.id))
        return if (stored.isGlobalSelectable) stored else LocalModelMode.DEFAULT_SCHOOL_BALANCED
    }

    fun set(mode: LocalModelMode) {
        val safe = if (mode.isGlobalSelectable) mode else LocalModelMode.DEFAULT_SCHOOL_BALANCED
        prefs.edit().putString(KEY_MODE, safe.id).commit()
    }

    fun resetToDefault() {
        set(LocalModelMode.DEFAULT_SCHOOL_BALANCED)
    }

    companion object {
        const val PREFS_NAME = "analysis_settings_v1"
        const val KEY_MODE = "local_model_mode"
    }
}
