import Foundation

/// What the widget shows. The app writes it, and the widget only reads it.
struct WidgetState: Codable, Equatable {
    /// Nil when there are no songs.
    var title: String?
    var songId: String?
    var isPlaying = false

    static let folder = FileManager.default
        .containerURL(forSecurityApplicationGroupIdentifier: "group.com.a1573595.musicplayer")?
        .appending(path: "Widget", directoryHint: .isDirectory)

    private static let file = folder?.appending(path: "state.json")

    /// Nil until the app has read the songs for the first time.
    static func read() -> WidgetState? {
        guard let file, let data = try? Data(contentsOf: file) else { return nil }
        return try? JSONDecoder().decode(WidgetState.self, from: data)
    }

    func write() throws {
        guard var folder = Self.folder, let file = Self.file else { return }
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        // On the folder, because replacing a file drops the file's own setting.
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try folder.setResourceValues(values)
        try JSONEncoder().encode(self).write(to: file, options: .atomic)
    }
}
