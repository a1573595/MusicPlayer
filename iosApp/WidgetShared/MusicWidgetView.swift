import AppIntents
import SwiftUI
import WidgetKit

struct MusicWidgetView: View {
    let state: WidgetState?
    let isWide: Bool

    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.widgetRenderingMode) private var renderingMode

    private var colors: VinylColors {
        if renderingMode != .fullColor { return .tinted }
        return colorScheme == .dark ? .dark : .light
    }

    private var hasSong: Bool { state?.title != nil }

    var body: some View {
        GeometryReader { space in
            if isWide { wide(space.size) } else { small(space.size) }
        }
        .widgetAccentable()
        // Larger text leaves no room for the title and the buttons.
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
        .containerBackground(colors.background, for: .widget)
    }

    private func small(_ size: CGSize) -> some View {
        VStack(spacing: 0) {
            VStack(alignment: .leading, spacing: 4) {
                VinylDisc(colors: colors, size: min(size.height - (hasSong ? 114 : 70), 64))
                if !hasSong { Spacer(minLength: 0) }
                Title(state: state, size: 15).layoutPriority(1)
            }
            .padding(.vertical, 2)
            .padding(.horizontal, 16)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)

            // Without padding at the sides, or the smallest widgets have no room for three buttons.
            if hasSong { buttons }
        }
        .padding(.vertical, 12)
        .foregroundStyle(colors.text)
    }

    private func wide(_ size: CGSize) -> some View {
        HStack(spacing: 16) {
            VinylDisc(colors: colors, size: min(size.height - 32, size.width - 186))
            VStack(spacing: 0) {
                Title(state: state, size: 18)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
                if hasSong { buttons }
            }
        }
        .padding(16)
        .foregroundStyle(colors.text)
    }

    private var buttons: some View {
        HStack(spacing: 0) {
            button(.previous, "Previous", "widget_previous") { SkipShape().scaleEffect(x: -1) }
            if state?.isPlaying == true {
                button(.pause, "Pause", "widget_play") { PlayPauseIcon(colors: colors, shape: PauseShape()) }
            } else {
                button(.play, "Play", "widget_play") { PlayPauseIcon(colors: colors, shape: PlayShape()) }
            }
            button(.next, "Next", "widget_next") { SkipShape() }
        }
        .buttonStyle(.plain)
    }

    private func button(
        _ command: PlayerCommand,
        _ label: LocalizedStringKey,
        _ identifier: String,
        icon: () -> some View
    ) -> some View {
        Button(intent: PlayerIntent(command, shownSongId: state?.songId)) {
            icon()
                .frame(maxWidth: .infinity, minHeight: 44, maxHeight: 44)
                .contentShape(Rectangle())
                .accessibilityElement()
        }
        .accessibilityLabel(label)
        .accessibilityIdentifier(identifier)
    }
}

private struct Title: View {
    let state: WidgetState?
    @ScaledMetric private var size: Double

    init(state: WidgetState?, size: Double) {
        self.state = state
        _size = ScaledMetric(wrappedValue: size, relativeTo: .headline)
    }

    var body: some View {
        text
            .font(.system(size: size, weight: .semibold))
            .lineLimit(2)
            .accessibilityIdentifier("widget_title")
            .overlay {
                if state?.title != nil {
                    // The buttons of a widget also take taps about 15 points outside their frames, but not from a button.
                    Button(intent: OpenAppIntent()) { Color.clear.contentShape(Rectangle()) }
                        .buttonStyle(.plain)
                        .accessibilityHidden(true)
                }
            }
    }

    private var text: Text {
        guard let state else { return Text("Open the app to load songs") }
        return state.title.map { Text(verbatim: $0) } ?? Text("No song found")
    }
}
