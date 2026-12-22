import XCTest

/// The system's question about the music library. The first button refuses, the second one allows.
let musicPermissionAlert = XCUIApplication(bundleIdentifier: "com.apple.springboard").alerts.firstMatch

/// Waits for an element that a fresh install shows only after the question is answered.
func waitForElementBehindMusicPermission(_ element: XCUIElement, timeout: TimeInterval) -> Bool {
    let deadline = Date().addingTimeInterval(timeout)
    while Date() < deadline {
        if element.exists { return true }
        if musicPermissionAlert.exists { musicPermissionAlert.buttons.element(boundBy: 0).tap() }
        usleep(200_000)
    }
    return element.exists
}
