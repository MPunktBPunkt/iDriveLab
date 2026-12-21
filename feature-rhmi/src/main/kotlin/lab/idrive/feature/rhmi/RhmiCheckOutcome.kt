package lab.idrive.feature.rhmi

import lab.idrive.protocol.etch.RhmiResourceCacheFlag
import lab.idrive.protocol.etch.parseRhmiResourceCacheFlag

/** UI-facing alias for [RhmiResourceCacheFlag]. */
typealias RhmiCheckOutcome = RhmiResourceCacheFlag

internal fun parseRhmiCheckOutcome(semantic: Map<String, String>): RhmiCheckOutcome =
    parseRhmiResourceCacheFlag(semantic)