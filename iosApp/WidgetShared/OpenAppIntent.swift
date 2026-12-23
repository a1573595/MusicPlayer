import AppIntents

struct OpenAppIntent: AppIntent {
    static let title: LocalizedStringResource = "MusicPlayer"
    static let isDiscoverable = false
    static let openAppWhenRun = true

    func perform() async throws -> some IntentResult {
        .result()
    }
}
