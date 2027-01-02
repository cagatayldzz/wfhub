import SwiftUI
import WidgetKit

@main
struct WFHubWidgets: WidgetBundle {
  var body: some Widget {
    CyclesWidget()
    BaroWidget()
    ChecklistWidget()
  }
}
