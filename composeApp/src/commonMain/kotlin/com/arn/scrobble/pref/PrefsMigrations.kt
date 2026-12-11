package com.arn.scrobble.pref

import androidx.datastore.core.DataMigration
import com.arn.scrobble.api.AccountType


class MainPrefsMigration6 : DataMigration<MainPrefs> {
    private val version = 8

    override suspend fun shouldMigrate(currentData: MainPrefs) =
        currentData.version < version

    override suspend fun migrate(currentData: MainPrefs): MainPrefs {
        return currentData.copy(
            scrobbleAccounts = currentData.scrobbleAccounts.filter { it.type == AccountType.LASTFM },
            drawerData = currentData.drawerData.filterKeys { it == AccountType.LASTFM },
            currentAccountType = AccountType.LASTFM,
            version = version,
        )
    }

    override suspend fun cleanUp() {

    }
}