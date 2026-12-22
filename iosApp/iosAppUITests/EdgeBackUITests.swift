import XCTest

/// Needs at least one song in the app's Documents folder.
final class EdgeBackUITests: XCTestCase {
    /// iOS completes the gesture above 100 points a second, whatever the distance.
    private let slow = XCUIGestureVelocity(60)

    private let app = XCUIApplication()
    private lazy var miniPlayer = element("bottom_mini_player_content")
    private lazy var backButton = element("play_song_back_button")

    override func setUpWithError() throws {
        continueAfterFailure = false
        app.launch()
        try XCTSkipUnless(
            waitForElementBehindMusicPermission(miniPlayer, timeout: 15),
            "No songs in the Documents folder"
        )
        miniPlayer.tap()
        assertOnPlayer()
    }

    func testShortDragFromTheEdgeStaysOnThePlayer() {
        dragFromTheEdge(to: 0.2)

        sleep(2)
        assertOnPlayer()
    }

    func testLongDragFromTheEdgeReturnsToTheList() {
        dragFromTheEdge(to: 0.6)

        XCTAssertTrue(backButton.waitForNonExistence(timeout: 5))
        XCTAssertTrue(miniPlayer.exists)

        miniPlayer.tap()
        assertOnPlayer()
    }

    private func assertOnPlayer() {
        XCTAssertTrue(backButton.waitForExistence(timeout: 5))
        XCTAssertTrue(miniPlayer.waitForNonExistence(timeout: 5))
    }

    private func dragFromTheEdge(to fraction: Double) {
        let start = app.coordinate(withNormalizedOffset: CGVector(dx: 0, dy: 0.5))
        let end = app.coordinate(withNormalizedOffset: CGVector(dx: fraction, dy: 0.5))
        start.press(forDuration: 0.05, thenDragTo: end, withVelocity: slow, thenHoldForDuration: 1.5)
    }

    private func element(_ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier]
    }
}
