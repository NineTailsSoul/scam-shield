package com.scamshield.app.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import com.scamshield.app.service.checker.ByAnsweredNumber
import com.scamshield.app.service.checker.ByContact
import com.scamshield.app.service.checker.ByDefault
import com.scamshield.app.service.checker.ByDialedNumber
import com.scamshield.app.service.checker.ByEmergencyCall
import com.scamshield.app.service.checker.ByEmergencySituation
import com.scamshield.app.service.checker.ByNonContact
import com.scamshield.app.service.checker.ByOffTime
import com.scamshield.app.service.checker.ByRepeatedCall
import com.scamshield.app.service.checker.BySTIR
import com.scamshield.app.service.checker.BySpamDb
import com.scamshield.app.service.checker.ICheckResult

val myModule = SerializersModule {
    polymorphic(ICheckResult::class) {
        subclass(ByDefault::class)
        subclass(ByContact::class)
        subclass(ByNonContact::class)
        subclass(ByRepeatedCall::class)
        subclass(ByDialedNumber::class)
        subclass(ByAnsweredNumber::class)
        subclass(ByOffTime::class)
        subclass(ByEmergencyCall::class)
        subclass(ByEmergencySituation::class)
        subclass(BySTIR::class)
        subclass(BySpamDb::class)
    }
}

val MyJson = Json {
    serializersModule = myModule
    ignoreUnknownKeys = true
}

val PermissiveJson = Json {
    serializersModule = myModule
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}
