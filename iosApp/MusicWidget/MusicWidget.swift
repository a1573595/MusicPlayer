import SwiftUI
import WidgetKit

@main
struct MusicWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "MusicWidget", provider: StateProvider()) { entry in
            MusicWidgetView(state: entry.state)
        }
        .configurationDisplayName("MusicPlayer")
        .description("Control music playback.")
        .supportedFamilies([.systemSmall])
        .contentMarginsDisabled()
    }
}

private struct StateEntry: TimelineEntry {
    let date = Date.now
    var state: WidgetState?
}

private struct StateProvider: TimelineProvider {
    func placeholder(in context: Context) -> StateEntry {
        StateEntry()
    }

    func getSnapshot(in context: Context, completion: @escaping (StateEntry) -> Void) {
        completion(StateEntry(state: WidgetState.read()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<StateEntry>) -> Void) {
        completion(Timeline(entries: [StateEntry(state: WidgetState.read())], policy: .never))
    }
}
