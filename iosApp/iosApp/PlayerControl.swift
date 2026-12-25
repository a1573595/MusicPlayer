import Shared

@MainActor
enum PlayerControl {
    static func run(_ command: PlayerCommand, shownSongId: String?) async {
        _ = try? await IosPlayerKt.player.runWidgetCommand(command: command.shared, shownSongId: shownSongId)
        // The system reads the state again as soon as the button's action returns.
        WidgetSync.save()
    }
}

private extension PlayerCommand {
    var shared: WidgetCommand {
        switch self {
        case .play: .play
        case .pause: .pause
        case .previous: .previous
        case .next: .next
        }
    }
}
