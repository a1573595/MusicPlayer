import SwiftUI

@main
struct iOSApp: App {
    init() {
        WidgetSync.start()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
