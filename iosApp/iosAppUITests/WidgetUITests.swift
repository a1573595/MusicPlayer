import XCTest

/// Needs an app with at least two readable songs in its Documents folder, and a home screen without its widget.
final class WidgetUITests: XCTestCase {
    private let home = HomeScreen()
    private let app = XCUIApplication()
    private let play = ["Play", "播放"]
    private let pause = ["Pause", "暫停"]

    override func setUp() {
        continueAfterFailure = false
    }

    override func tearDown() {
        home.removeWidget()
    }

    func testSmallWidget_controlsTheAppThatIsNotRunning() {
        assertWidgetControlsTheAppThatIsNotRunning(page: 0)
    }

    func testMediumWidget_controlsTheAppThatIsNotRunning() {
        assertWidgetControlsTheAppThatIsNotRunning(page: 1)
    }

    func testPlayingFromTheWidget_leavesThePermissionQuestionToTheFirstOpening() {
        home.addWidget()
        openAppAndClose()
        app.resetAuthorizationStatus(for: .mediaLibrary)
        home.show()

        home.playButton.tap()

        assertPlayButton(is: pause)
        XCTAssertFalse(home.permissionQuestion.waitForExistence(timeout: 5))
        XCTAssertEqual(app.state, .runningBackground)

        home.title.tap()

        XCTAssertTrue(home.permissionQuestion.waitForExistence(timeout: 10))
        home.permissionQuestion.buttons.element(boundBy: 0).tap()
        home.show()
        assertPlayButton(is: pause)
    }

    func testOpeningTheAppRightAfterPlay_stillPlaysTheShownSong() {
        home.addWidget()
        openAppAndClose()
        home.show()
        home.button("widget_next").tap()
        assertPlayButton(is: pause)

        for round in 1...5 {
            home.openApp()
            home.closeApp()
            home.show()
            assertPlayButton(is: play)
            let song = home.title.label

            home.playButton.tap()
            // iOS 27 ignores the widget while the action of a button still runs.
            for _ in 1...5 where app.state != .runningForeground {
                home.title.tap()
                _ = app.wait(for: .runningForeground, timeout: 2)
            }

            XCTAssertEqual(app.state, .runningForeground, "round \(round)")
            home.show()
            assertPlayButton(is: pause)
            XCTAssertEqual(home.title.label, song, "round \(round)")
        }
    }

    private func assertWidgetControlsTheAppThatIsNotRunning(page: Int) {
        home.addWidget(page: page)
        openAppAndClose()
        home.show()
        assertPlayButton(is: play)
        for identifier in ["widget_previous", "widget_play", "widget_next"] {
            let frame = home.button(identifier).frame
            XCTAssertGreaterThanOrEqual(min(frame.width, frame.height), 44, "\(identifier) \(frame)")
        }

        home.playButton.tap()
        assertPlayButton(is: pause)
        XCTAssertEqual(app.state, .runningBackground)

        let first = home.title.label
        home.button("widget_next").tap()
        waitFor(home.title, NSPredicate(format: "label != %@", first))
        assertPlayButton(is: pause)

        home.button("widget_previous").tap()
        waitFor(home.title, NSPredicate(format: "label == %@", first))

        home.playButton.tap()
        assertPlayButton(is: play)

        home.title.tap()
        XCTAssertTrue(app.wait(for: .runningForeground, timeout: 10))
    }

    /// Reads the songs, which the widget needs to show one, and leaves the app not running.
    private func openAppAndClose() {
        home.openApp()
        XCTAssertTrue(
            waitForElementBehindMusicPermission(app.descendants(matching: .any)["song_list"], timeout: 60)
        )
        home.closeApp()
    }

    private func assertPlayButton(is labels: [String], line: UInt = #line) {
        waitFor(home.playButton, NSPredicate(format: "label IN %@", labels), line: line)
    }

    private func waitFor(_ element: XCUIElement, _ predicate: NSPredicate, line: UInt = #line) {
        let isTrue = XCTNSPredicateExpectation(predicate: predicate, object: element)
        let result = XCTWaiter.wait(for: [isTrue], timeout: 20)
        XCTAssertEqual(result, .completed, "\(predicate), but it is \(element.label)", line: line)
    }
}
