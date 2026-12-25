import SwiftUI

/// The colors of the shared theme, which the widget cannot use because it does not contain the Kotlin code.
struct VinylColors {
    let background, text, button, onButton, disc, rim, groove, shine: Color

    static let light = VinylColors(
        background: Color(hex: 0xFAF3E7), text: Color(hex: 0x2B2119),
        button: Color(hex: 0xEF9F27), onButton: Color(hex: 0x412402),
        disc: Color(hex: 0x1B1714), rim: Color(hex: 0x1B1714), groove: Color(hex: 0x4A3E33), shine: Color(hex: 0x8C7B6A)
    )

    static let dark = VinylColors(
        background: Color(hex: 0x1B1714), text: Color(hex: 0xF5E9DA),
        button: Color(hex: 0xEF9F27), onButton: Color(hex: 0x412402),
        disc: Color(hex: 0x0C0A09), rim: Color(hex: 0x8C7B6A), groove: Color(hex: 0x3A312A), shine: Color(hex: 0x8C7B6A)
    )

    /// The system replaces every color with its own then, and keeps only the opacity.
    static let tinted = VinylColors(
        background: .clear, text: .white,
        button: .white.opacity(0.28), onButton: .white,
        disc: .white.opacity(0.12), rim: .white, groove: .white.opacity(0.4), shine: .white.opacity(0.7),
        isTinted: true
    )

    var isTinted = false
}

struct VinylDisc: View {
    let colors: VinylColors
    let size: Double

    var body: some View {
        Canvas { context, space in
            let radius = min(space.width, space.height) / 2
            let center = CGPoint(x: space.width / 2, y: space.height / 2)
            func circle(_ fraction: Double) -> Path {
                Path { $0.addArc(center: center, radius: radius * fraction, startAngle: .zero, endAngle: .degrees(360), clockwise: false) }
            }

            context.fill(circle(0.98), with: .color(colors.disc))
            context.stroke(circle(0.98), with: .color(colors.rim), lineWidth: max(radius / 50, 0.9))
            for groove in radius > 35 ? [0.46, 0.55, 0.64, 0.73, 0.82, 0.91] : [0.55, 0.72, 0.88] {
                context.stroke(circle(groove), with: .color(colors.groove), lineWidth: 1)
            }
            for start in [-88.8, 91.2] {
                let shine = Path {
                    $0.addArc(
                        center: center, radius: radius * 0.87,
                        startAngle: .degrees(start), endAngle: .degrees(start + 37.6), clockwise: false
                    )
                }
                context.stroke(
                    shine,
                    with: .color(colors.shine.opacity(0.75)),
                    style: StrokeStyle(lineWidth: max(radius * 0.036, 1), lineCap: .round)
                )
            }
            context.fill(circle(0.34), with: .color(colors.isTinted ? colors.text : colors.button))
            if colors.isTinted { context.blendMode = .destinationOut }
            context.fill(circle(0.06), with: .color(colors.isTinted ? .black : colors.disc))
        }
        .aspectRatio(1, contentMode: .fit)
        .frame(maxWidth: size, maxHeight: size)
        .accessibilityHidden(true)
    }
}

struct PlayPauseIcon<Icon: Shape>: View {
    let colors: VinylColors
    let shape: Icon

    var body: some View {
        shape
            .fill(colors.onButton)
            .frame(width: 42, height: 42)
            .background(colors.button, in: Circle())
    }
}

/// A triangle and a bar, drawn around the center like the icons of the app.
struct SkipShape: Shape {
    func path(in rect: CGRect) -> Path {
        Path {
            $0.addLines([CGPoint(x: -10, y: -10), CGPoint(x: 5, y: 0), CGPoint(x: -10, y: 10)])
            $0.closeSubpath()
            $0.addRoundedRect(in: CGRect(x: 6.5, y: -10, width: 3.6, height: 20), cornerSize: CGSize(width: 1.2, height: 1.2))
        }
        .offsetBy(dx: rect.midX, dy: rect.midY)
    }
}

struct PlayShape: Shape {
    func path(in rect: CGRect) -> Path {
        let triangle = Path {
            $0.addLines([CGPoint(x: -5.5, y: -9), CGPoint(x: 9, y: 0), CGPoint(x: -5.5, y: 9)])
            $0.closeSubpath()
        }
        return triangle
            .union(triangle.strokedPath(StrokeStyle(lineWidth: 2, lineJoin: .round)))
            .offsetBy(dx: rect.midX, dy: rect.midY)
    }
}

struct PauseShape: Shape {
    func path(in rect: CGRect) -> Path {
        Path {
            for x in [-7.5, 2.5] {
                $0.addRoundedRect(in: CGRect(x: x, y: -9, width: 5, height: 18), cornerSize: CGSize(width: 1.3, height: 1.3))
            }
        }
        .offsetBy(dx: rect.midX, dy: rect.midY)
    }
}

private extension Color {
    init(hex: Int) {
        self.init(
            red: Double(hex >> 16 & 0xFF) / 255,
            green: Double(hex >> 8 & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255
        )
    }
}
