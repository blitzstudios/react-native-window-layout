require "json"

package = JSON.parse(File.read(File.join(__dir__, "package.json")))

Pod::Spec.new do |s|
  s.name         = "react-native-window-layout"
  s.module_name  = "RNWindowLayout"
  s.header_dir   = "RNWindowLayout"
  s.version      = package["version"]
  s.summary      = package["description"]
  s.homepage     = package["homepage"]
  s.license      = package["license"]
  s.authors      = "Blitz Studios, Inc."
  s.platforms    = { :ios => "16.0" }
  s.source       = { :git => "https://github.com/blitzstudios/react-native-window-layout.git", :tag => "#{s.version}" }

  s.source_files = "ios/**/*.{h,m,mm}"
  # The TurboModule's header pulls in C++; the app's Swift only ever sees these.
  s.public_header_files = "ios/WindowLayout.h", "ios/WindowLayoutController.h", "ios/WindowLayoutDeviceInfo.h"

  install_modules_dependencies(s)
end
