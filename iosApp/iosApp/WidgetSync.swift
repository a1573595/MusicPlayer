import Shared
import UIKit
import WidgetKit

/// Keeps the widget in step with the player, also while the app is in the background.
@MainActor
enum WidgetSync {
    static func start() {
        IosPlayerKt.watchPlayer { save() }

        NotificationCenter.default.addObserver(
            forName: UIApplication.willTerminateNotification,
            object: nil,
            queue: .main
        ) { _ in
            MainActor.assumeIsolated {
                var state = currentState
                state?.isPlaying = false
                save(state)
                // The app ends right after this, which would drop the widget's reload.
                Thread.sleep(forTimeInterval: 0.5)
            }
        }
    }

    static func save() {
        save(currentState)
    }

    private static var currentState: WidgetState? {
        WidgetState(IosPlayerKt.player.state.value as! PlaybackState)
    }

    private static func save(_ state: WidgetState?) {
        guard let state, state != WidgetState.read() else { return }
        try? state.write()
        WidgetCenter.shared.reloadAllTimelines()
    }
}

extension WidgetState {
    /// Nil while no songs are read, which must not replace what the widget shows.
    init?(_ player: PlaybackState) {
        guard player.songs != nil else { return nil }
        self.init(
            title: player.currentSong.map { SystemTextKt.toSystemText($0.name) },
            songId: player.currentSong?.id,
            isPlaying: player.isPlaying
        )
    }
}
