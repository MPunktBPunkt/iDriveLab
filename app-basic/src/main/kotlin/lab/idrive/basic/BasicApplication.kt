package lab.idrive.basic

import android.app.Application
import lab.idrive.runtime.MyBmwLogin
import lab.idrive.runtime.MyBmwTunnelSas
import java.net.Socket

class BasicApplication : Application(), MyBmwLogin {
  private val sas by lazy { MyBmwTunnelSas(this) }

    override suspend fun authenticate(tunnel: Socket): Boolean = sas.authenticate(tunnel)
}