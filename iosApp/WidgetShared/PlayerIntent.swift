import AppIntents

enum PlayerCommand: String {
    case play, pause, previous, next
}

/// A button of the widget. The system runs it in the app, even when the app was not running.
struct PlayerIntent: AudioPlaybackIntent {
    static let title: LocalizedStringResource = "Control music playback."
    static let isDiscoverable = false

    @Parameter(title: "Command") var command: String
    @Parameter(title: "Song") var shownSongId: String?

    init() {}

    init(_ command: PlayerCommand, shownSongId: String?) {
        self.command = command.rawValue
        self.shownSongId = shownSongId
    }

    func perform() async throws -> some IntentResult {
        if let command = PlayerCommand(rawValue: command) {
            await PlayerControl.run(command, shownSongId: shownSongId)
        }
        return .result()
    }
}
