package org.octavius.modules.games.form.category

import org.octavius.modules.games.localization.GamesTr

/**
 * Deskryptory treści, które twórca gry deklaruje w sklepie Steama. [id] to numer, którym Steam je podaje i pod
 * którym leżą w `games.categories.steam_content_descriptors`.
 */
enum class SteamContentDescriptor(val id: Int) {
    SomeNudityOrSexualContent(1),
    FrequentViolenceOrGore(2),
    AdultOnlySexualContent(3),
    FrequentNudityOrSexualContent(4),
    GeneralMatureContent(5);

    fun toDisplayString(): String = when (this) {
        SomeNudityOrSexualContent -> GamesTr.Steam.someNudityOrSexualContent()
        FrequentViolenceOrGore -> GamesTr.Steam.frequentViolenceOrGore()
        AdultOnlySexualContent -> GamesTr.Steam.adultOnlySexualContent()
        FrequentNudityOrSexualContent -> GamesTr.Steam.frequentNudityOrSexualContent()
        GeneralMatureContent -> GamesTr.Steam.generalMatureContent()
    }
}
