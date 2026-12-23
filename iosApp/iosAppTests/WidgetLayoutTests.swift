import SwiftUI
import XCTest
@testable import MusicPlayer

@MainActor
final class WidgetLayoutTests: XCTestCase {
    private let longTitle = String(repeating: "沿著海岸線一直走到最後一座燈塔熄滅為止", count: 3)
    private let buttons = ["widget_previous", "widget_play", "widget_next"]
    private var window: UIWindow!
    private var wasAccessibilityOn: Int32 = 0

    override func setUp() async throws {
        try await super.setUp()
        let scene = try XCTUnwrap(UIApplication.shared.connectedScenes.first as? UIWindowScene)
        window = UIWindow(windowScene: scene)
        wasAccessibilityOn = try accessibilityFunction("_AXSAutomationEnabled", as: (@convention(c) () -> Int32).self)()
        try setAccessibility(1)
    }

    override func tearDown() async throws {
        window.isHidden = true
        try setAccessibility(wasAccessibilityOn)
        try await super.tearDown()
    }

    func testSmallSize_hasRoomForEveryButtonAndTheTitle() throws {
        for side in [141.0, 148, 158] {
            for textSize in [DynamicTypeSize.large, .accessibility5] {
                try assertEverythingFits(isWide: false, CGSize(width: side, height: side), textSize)
            }
        }
    }

    func testMediumSize_hasRoomForEveryButtonAndTheTitle() throws {
        for textSize in [DynamicTypeSize.large, .accessibility5] {
            try assertEverythingFits(isWide: true, CGSize(width: 292, height: 141), textSize)
        }
    }

    func testMediumSize_hasTheDiscBesideTheTitle() throws {
        let frames = try show(WidgetState(title: "A"), isWide: true, CGSize(width: 292, height: 141))

        XCTAssertGreaterThanOrEqual(try XCTUnwrap(frames["widget_title"]).minX, 292 / 3)
        XCTAssertGreaterThanOrEqual(try XCTUnwrap(frames["widget_previous"]).minX, 292 / 3)
    }

    func testWithoutASong_thereAreNoButtons() throws {
        for (state, text) in [(nil, "Open the app to load songs"), (WidgetState(), "No song found")] {
            for (isWide, width) in [(false, 141.0), (true, 292)] {
                let frames = try show(state, isWide: isWide, CGSize(width: width, height: 141))
                XCTAssertEqual(Array(frames.keys), ["widget_title"], text)
            }
        }
    }

    private func assertEverythingFits(isWide: Bool, _ size: CGSize, _ textSize: DynamicTypeSize) throws {
        let message = "\(size) \(textSize)"
        let state = WidgetState(title: longTitle, songId: "1", isPlaying: true)
        let frames = try show(state, isWide: isWide, size, textSize)
        let bounds = CGRect(origin: .zero, size: size)
        XCTAssertEqual(Set(frames.keys), Set(buttons + ["widget_title"]), message)

        let title = try XCTUnwrap(frames["widget_title"], message)
        XCTAssertTrue(bounds.contains(title), "\(message) title \(title)")
        XCTAssertGreaterThan(title.height, 15, message)

        for identifier in buttons {
            let button = try XCTUnwrap(frames[identifier], "\(message) \(identifier)")
            XCTAssertGreaterThanOrEqual(button.width, 44, "\(message) \(identifier)")
            XCTAssertGreaterThanOrEqual(button.height, 44, "\(message) \(identifier)")
            XCTAssertTrue(bounds.contains(button), "\(message) \(identifier) \(button)")
            XCTAssertFalse(button.intersects(title), "\(message) \(identifier) \(button) title \(title)")
        }
    }

    /// The frames of everything a screen reader finds, by identifier.
    private func show(
        _ state: WidgetState?,
        isWide: Bool,
        _ size: CGSize,
        _ textSize: DynamicTypeSize = .large
    ) throws -> [String: CGRect] {
        let view = MusicWidgetView(state: state, isWide: isWide)
            .frame(width: size.width, height: size.height)
            .environment(\.dynamicTypeSize, textSize)
            .ignoresSafeArea()
        let controller = UIHostingController(rootView: view)
        window.frame = CGRect(origin: .zero, size: size)
        window.rootViewController = controller
        window.isHidden = false
        window.layoutIfNeeded()
        RunLoop.main.run(until: .now + 0.2)

        var frames: [String: CGRect] = [:]
        collect(controller.view, into: &frames)
        return frames
    }

    /// SwiftUI describes its views only while accessibility is on, and only private API turns it on inside the app.
    private func setAccessibility(_ isOn: Int32) throws {
        try accessibilityFunction("_AXSSetAutomationEnabled", as: (@convention(c) (Int32) -> Void).self)(isOn)
    }

    private func accessibilityFunction<Function>(_ name: String, as type: Function.Type) throws -> Function {
        let library = try XCTUnwrap(dlopen("/usr/lib/libAccessibility.dylib", RTLD_NOW))
        return unsafeBitCast(try XCTUnwrap(dlsym(library, name)), to: type)
    }

    private func collect(_ element: NSObject, into frames: inout [String: CGRect]) {
        // The elements SwiftUI makes have an identifier, but do not conform to UIAccessibilityIdentification.
        if element.isAccessibilityElement {
            let identifier = element.value(forKey: "accessibilityIdentifier") as? String
            frames[identifier ?? ""] = element.accessibilityFrame
        }
        (element.accessibilityElements as? [NSObject])?.forEach { collect($0, into: &frames) }
        (element as? UIView)?.subviews.forEach { collect($0, into: &frames) }
    }
}
