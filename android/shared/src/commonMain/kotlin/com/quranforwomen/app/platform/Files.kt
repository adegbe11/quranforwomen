package com.quranforwomen.app.platform

/** The few file operations the app uses, done by each platform. Paths are absolute. */
expect object Fs {
    fun exists(path: String): Boolean
    fun isDirectory(path: String): Boolean
    fun length(path: String): Long
    fun readBytes(path: String): ByteArray
    fun writeBytes(path: String, bytes: ByteArray)
    fun delete(path: String): Boolean
    fun rename(from: String, to: String): Boolean
    fun mkdirs(path: String): Boolean
    /** Names of the entries in a folder, or null if it is not a folder. */
    fun list(path: String): List<String>?
}

/** A file path, with the parts of java.io.File the app uses. */
class File(val path: String) {
    constructor(parent: File?, child: String) : this(if (parent == null) child else parent.path.trimEnd('/') + "/" + child)
    constructor(parent: String, child: String) : this(parent.trimEnd('/') + "/" + child)

    val name: String get() = path.trimEnd('/').substringAfterLast('/')
    val parentFile: File? get() = path.trimEnd('/').substringBeforeLast('/', "").takeIf { it.isNotEmpty() }?.let(::File)
    val parent: String? get() = parentFile?.path
    val absolutePath: String get() = path
    val isFile: Boolean get() = Fs.exists(path) && !Fs.isDirectory(path)
    val isDirectory: Boolean get() = Fs.isDirectory(path)
    val nameWithoutExtension: String get() = name.substringBeforeLast('.')
    val extension: String get() = name.substringAfterLast('.', "")

    fun exists(): Boolean = Fs.exists(path)
    fun length(): Long = if (Fs.exists(path)) Fs.length(path) else 0L
    fun delete(): Boolean = if (isDirectory) deleteRecursively() else Fs.delete(path)
    fun deleteRecursively(): Boolean {
        listFiles()?.forEach { it.deleteRecursively() }
        return Fs.delete(path)
    }
    fun renameTo(dest: File): Boolean = Fs.rename(path, dest.path)
    fun mkdirs(): Boolean = Fs.mkdirs(path)
    fun listFiles(): Array<File>? = Fs.list(path)?.map { File(this, it) }?.toTypedArray()
    fun readBytes(): ByteArray = Fs.readBytes(path)
    fun writeBytes(bytes: ByteArray) {
        parentFile?.let { if (!it.exists()) it.mkdirs() }
        Fs.writeBytes(path, bytes)
    }
    fun readText(): String = Fs.readBytes(path).decodeToString()
    fun writeText(text: String) = writeBytes(text.encodeToByteArray())
    fun resolve(child: String) = File(this, child)
    fun walkTopDown(): Sequence<File> = sequence {
        yield(this@File)
        if (isDirectory) listFiles()?.forEach { yieldAll(it.walkTopDown()) }
    }

    override fun equals(other: Any?) = other is File && other.path == path
    override fun hashCode() = path.hashCode()
    override fun toString() = path
}
