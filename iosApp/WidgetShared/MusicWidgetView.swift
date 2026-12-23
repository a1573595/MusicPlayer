import AppIntents
import SwiftUI
import WidgetKit

struct MusicWidgetView: View {
    let state: WidgetState?

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            title
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
                .padding(.horizontal, 12)
            if state?.title != nil {
                HStack(spacing: 0) {
                    button(.previous, "Previous", "backward.end.fill", identifier: "widget_previous")
                    if state?.isPlaying == true {
                        button(.pause, "Pause", "pause.fill", identifier: "widget_play")
                    } else {
                        button(.play, "Play", "play.fill", identifier: "widget_play")
                    }
                    button(.next, "Next", "forward.end.fill", identifier: "widget_next")
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.vertical, 12)
        .containerBackground(.background, for: .widget)
    }

    private var title: some View {
        Group {
            if let state {
                state.title.map { Text(verbatim: $0) } ?? Text("No song found")
            } else {
                Text("Open the app to load songs")
            }
        }
        .lineLimit(2)
        .accessibilityIdentifier("widget_title")
    }

    private func button(
        _ command: PlayerCommand,
        _ label: LocalizedStringKey,
        _ image: String,
        identifier: String
    ) -> some View {
        Button(intent: PlayerIntent(command, shownSongId: state?.songId)) {
            Image(systemName: image)
                .frame(maxWidth: .infinity, minHeight: 44)
                .contentShape(Rectangle())
        }
        .accessibilityLabel(label)
        .accessibilityIdentifier(identifier)
    }
}
