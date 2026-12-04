import SwiftUI
import UIKit

extension Color {
  init(hex: UInt32) {
    self.init(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
  }
}

/// Soft particles drifting behind the screens (snow, sparks, spores...).
///
/// They are a set of Core Animation layers with repeating animations: the system's render server moves them at the refresh
/// rate of the display, so the app does no work per frame (no redraws, no timers, no layout) and they cannot make scrolling
/// drop frames.
struct ParticleField: UIViewRepresentable {
  let particles: AppTheme.Particles
  let dark: Bool

  func makeUIView(context: Context) -> ParticleView { ParticleView(particles: particles) }

  func updateUIView(_ view: ParticleView, context: Context) { view.dark = dark }
}

/// A view that holds one small layer per particle. Each one crosses the screen from one edge to the other and starts again,
/// swaying a little to the sides; every particle has its own size, speed and starting point, so the screen is full from
/// the first frame.
final class ParticleView: UIView {
  private struct Particle {
    let x: CGFloat
    let phase: Double
    let speed: CGFloat
    let diameter: CGFloat
    let sway: CGFloat
    let swayDuration: Double
    let swayPhase: Double
    let opacity: Float
  }

  private let spec: AppTheme.Particles
  private let particles: [Particle]
  private let darkImage: UIImage?
  private let lightImage: UIImage?

  var dark = true {
    didSet { if dark != oldValue { applyColor() } }
  }

  private var builtSize = CGSize.zero
  private var layers: [CALayer] = []

  init(particles spec: AppTheme.Particles) {
    self.spec = spec
    self.particles = (0..<spec.count).map { _ in
      Particle(
        x: .random(in: 0...1), phase: .random(in: 0...1), speed: .random(in: spec.speed), diameter: .random(in: 2.8...6.5),
        sway: .random(in: 6...20), swayDuration: .random(in: 2.5...5.5), swayPhase: .random(in: 0...1), opacity: .random(in: 0.35...0.85))
    }
    self.darkImage = Self.image(spec.dark)
    self.lightImage = Self.image(spec.light)
    super.init(frame: .zero)
    isUserInteractionEnabled = false
    isOpaque = false
  }

  required init?(coder: NSCoder) { fatalError("init(coder:) is not used") }

  override func layoutSubviews() {
    super.layoutSubviews()
    guard bounds.size != builtSize, bounds.width > 0, bounds.height > 0 else { return }
    builtSize = bounds.size
    rebuild()
  }

  /// Starts the animations again whenever the view is put in a window (they are not kept while it is out of one).
  override func didMoveToWindow() {
    super.didMoveToWindow()
    if window != nil, !layers.isEmpty { rebuild() }
  }

  private func rebuild() {
    layers.forEach { $0.removeFromSuperlayer() }
    layers = particles.map { particle in
      let layer = CALayer()
      layer.bounds = CGRect(x: 0, y: 0, width: particle.diameter, height: particle.diameter * spec.stretch)
      layer.position = CGPoint(x: particle.x * bounds.width, y: -particle.diameter)
      layer.opacity = particle.opacity
      layer.contents = (dark ? darkImage : lightImage)?.cgImage
      layer.add(travel(particle), forKey: "travel")
      layer.add(sway(particle), forKey: "sway")
      self.layer.addSublayer(layer)
      return layer
    }
  }

  private func travel(_ particle: Particle) -> CABasicAnimation {
    let length = particle.diameter * spec.stretch
    let distance = bounds.height + 2 * length
    let start = -length
    let end = bounds.height + length
    let animation = CABasicAnimation(keyPath: "position.y")
    animation.fromValue = spec.rising ? end : start
    animation.toValue = spec.rising ? start : end
    animation.duration = Double(distance / particle.speed)
    animation.timeOffset = particle.phase * animation.duration
    animation.repeatCount = .infinity
    animation.timingFunction = CAMediaTimingFunction(name: .linear)
    animation.isRemovedOnCompletion = false
    return animation
  }

  private func sway(_ particle: Particle) -> CABasicAnimation {
    let animation = CABasicAnimation(keyPath: "position.x")
    animation.fromValue = -particle.sway
    animation.toValue = particle.sway
    animation.isAdditive = true
    animation.duration = particle.swayDuration
    animation.timeOffset = particle.swayPhase * particle.swayDuration
    animation.autoreverses = true
    animation.repeatCount = .infinity
    animation.timingFunction = CAMediaTimingFunction(name: .easeInEaseOut)
    animation.isRemovedOnCompletion = false
    return animation
  }

  private func applyColor() {
    let image = (dark ? darkImage : lightImage)?.cgImage
    layers.forEach { $0.contents = image }
  }

  /// A soft round particle (24 px, one pixel per point; a layer shows it at the size of its particle).
  private static func image(_ hex: UInt32) -> UIImage? {
    let color = UIColor(
      red: CGFloat((hex >> 16) & 0xFF) / 255, green: CGFloat((hex >> 8) & 0xFF) / 255, blue: CGFloat(hex & 0xFF) / 255, alpha: 1)
    let size = CGSize(width: 24, height: 24)
    let format = UIGraphicsImageRendererFormat()
    format.scale = 1
    return UIGraphicsImageRenderer(size: size, format: format).image { renderer in
      let colors = [color.cgColor, color.withAlphaComponent(0).cgColor] as CFArray
      guard let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(), colors: colors, locations: [0.4, 1]) else { return }
      let middle = CGPoint(x: size.width / 2, y: size.height / 2)
      renderer.cgContext.drawRadialGradient(gradient, startCenter: middle, startRadius: 0, endCenter: middle, endRadius: size.width / 2, options: [])
    }
  }
}
