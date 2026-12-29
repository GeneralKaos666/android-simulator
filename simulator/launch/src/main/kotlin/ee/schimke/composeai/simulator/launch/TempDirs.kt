package ee.schimke.composeai.simulator.launch

import java.io.File
import java.nio.file.Files

/**
 * Temporary directories for work directories and Unix socket directories.
 *
 * A Unix domain socket path has a short platform limit (about 108 bytes on Linux and Android), so a
 * directory that will hold one is made under the shortest writable temporary root that leaves room
 * for it, rather than under a caller's path that may be long (a checkout, or Termux's nested home).
 */
internal object TempDirs {
  private const val UNIX_SOCKET_PATH_LIMIT = 100

  /**
   * A fresh directory named [prefix]. With [socketName], the path of [socketName] inside it stays
   * under the Unix socket limit where a suitable root exists; [preferred] is the fallback.
   */
  fun create(prefix: String, preferred: File, socketName: String? = null): File {
    if (socketName == null) {
      preferred.absoluteFile.also(File::mkdirs)
      return Files.createTempDirectory(preferred.absoluteFile.toPath(), prefix).toFile()
    }
    val roots = buildList {
      val env = System.getenv()
      env["TMPDIR"]?.let { add(File(it)) }
      env["PREFIX"]?.let { add(File(it, "tmp")) }
      System.getProperty("java.io.tmpdir")?.let { add(File(it)) }
      add(File("/tmp"))
    }
      .map { it.absoluteFile }
      .filter { it.isDirectory && it.canWrite() }
      .distinctBy { it.path }
      .sortedBy { it.path.length }
    for (root in roots) {
      // A separator, the prefix, a 19-digit random suffix (20 to spare), a separator and the
      // socket's name.
      val length = root.path.length + 1 + prefix.length + 20 + 1 + socketName.length
      if (length > UNIX_SOCKET_PATH_LIMIT) continue
      runCatching {
        return Files.createTempDirectory(root.toPath(), prefix).toFile()
      }
    }
    preferred.absoluteFile.also(File::mkdirs)
    return Files.createTempDirectory(preferred.absoluteFile.toPath(), prefix).toFile()
  }
}
