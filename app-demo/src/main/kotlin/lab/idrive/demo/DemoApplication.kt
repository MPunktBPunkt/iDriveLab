package lab.idrive.demo

import android.app.Application
import lab.idrive.runtime.MyBmwLogin
import lab.idrive.runtime.MyBmwTunnelSas
import java.net.Socket

class DemoApplication : Application(), MyBmwLogin {
    private val sas by lazy { MyBmwTunnelSas(this) }

    override suspend fun authenticate(tunnel: Socket): Boolean = sas.authenticate(tunnel)
}