package rs.majstor.parkiranje

import android.app.Application
import rs.majstor.parkiranje.data.AppStore
import rs.majstor.parkiranje.reminder.Notifications

class ParkingApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppStore.init(this)
        AppStore.pruneSessions()
        Notifications.createChannels(this)
    }
}
