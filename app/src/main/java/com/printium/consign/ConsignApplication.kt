package com.printium.consign

import android.app.Application
import com.printium.consign.data.CoreRepository
import com.printium.consign.data.DatabaseProvider

class ConsignApplication : Application() {
    val repository by lazy { CoreRepository(DatabaseProvider.get(this)) }
}
