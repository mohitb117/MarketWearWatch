import Lake
open Lake DSL

require LemmaScript from ".pdd-kit/vendor/LemmaScript"

package app where
  packagesDir := ".pdd-kit/vendor/LemmaScript/.lake/packages"

@[default_target]
lean_lib SrcUtils where
  srcDir := "src/utils"
  roots := #[
    `«bipolarGaugeMath.types»,
    `«bipolarGaugeMath.def»,
    `«bipolarGaugeMath.proof»,
    `«bipolarGaugeMath.test.types»,
    `«bipolarGaugeMath.test.def»,
    `«bipolarGaugeMath.test.proof»
  ]
