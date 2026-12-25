import Shared
import XCTest
@testable import MusicPlayer

@MainActor
final class WidgetStateTests: XCTestCase {
    private let song = Song(id: "file:a.mp3", name: "A", author: "Artist", duration: 1000)

    override func tearDown() async throws {
        WidgetSync.save()
        try await super.tearDown()
    }

    func testPlayerWithASong_showsItsNameAndWhetherItPlays() {
        for isPlaying in [true, false] {
            XCTAssertEqual(
                WidgetState(player([song], current: song, isPlaying: isPlaying)),
                WidgetState(title: "A", songId: "file:a.mp3", isPlaying: isPlaying)
            )
        }
    }

    func testPlayerWithoutSongs_hasNoTitle() {
        XCTAssertEqual(WidgetState(player([])), WidgetState(title: nil, songId: nil, isPlaying: false))
    }

    func testPlayerThatHasNotReadTheSongs_leavesTheWidgetAlone() {
        XCTAssertNil(WidgetState(player(nil)))
    }

    func testLongTitle_isCutTo200CharactersButTheIdIsNot() {
        let id = "file:" + String(repeating: "b", count: 250)
        let long = Song(id: id, name: String(repeating: "a", count: 600_000), author: "", duration: 1000)

        let state = WidgetState(player([long], current: long))

        XCTAssertEqual(state?.title, String(repeating: "a", count: 200))
        XCTAssertEqual(state?.songId, id)
    }

    func testStateSurvivesBeingWritten() throws {
        for state in [WidgetState(title: "歌名 🎵", songId: "file:a.mp3", isPlaying: true), WidgetState()] {
            try state.write()
            XCTAssertEqual(WidgetState.read(), state)
        }
    }

    func testFolderStaysOutOfBackupsAfterTheFileIsReplaced() throws {
        try WidgetState(title: "A").write()
        try WidgetState(title: "B").write()

        let folder = URL(fileURLWithPath: try XCTUnwrap(WidgetState.folder).path)
        XCTAssertEqual(try folder.resourceValues(forKeys: [.isExcludedFromBackupKey]).isExcludedFromBackup, true)
    }

    func testPauseWhileNothingPlays_isWrittenBeforeTheButtonReturns() async throws {
        await PlayerControl.run(.pause, shownSongId: nil)
        try WidgetState(title: "A", songId: "file:a.mp3", isPlaying: true).write()

        await PlayerControl.run(.pause, shownSongId: "file:a.mp3")

        XCTAssertEqual(WidgetState.read()?.isPlaying, false)
    }

    private func player(_ songs: [Song]?, current: Song? = nil, isPlaying: Bool = false) -> PlaybackState {
        PlaybackState(
            songs: songs, isLoading: false, currentSong: current,
            isPlaying: isPlaying, isRepeat: false, isRandom: false
        )
    }
}
