import SwiftUI
import WidgetKit

@main
struct MusicWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "MusicWidget", provider: StateProvider()) { entry in
            MusicWidgetView(state: entry.state, isWide: entry.isWide)
        }
        .configurationDisplayName("MusicPlayer")
        .description("Control music playback.")
        .supportedFamilies([.systemSmall, .systemMedium])
        .contentMarginsDisabled()
    }
}

private struct StateEntry: TimelineEntry {
    let date = Date.now
    let state: WidgetState?
    let isWide: Bool
}

private struct StateProvider: TimelineProvider {
    func placeholder(in context: Context) -> StateEntry {
        entry(in: context)
    }

    func getSnapshot(in context: Context, completion: @escaping (StateEntry) -> Void) {
        completion(entry(in: context))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<StateEntry>) -> Void) {
        completion(Timeline(entries: [entry(in: context)], policy: .never))
    }

    private func entry(in context: Context) -> StateEntry {
        StateEntry(state: WidgetState.read(), isWide: context.family == .systemMedium)
    }
}
