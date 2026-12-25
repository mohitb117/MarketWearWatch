import «bipolarGaugeMath.def»

prove_correct clampProgressUnits by
  velvet_vcgen [clampProgressUnits]
  all_goals (dsimp [Pure.clampProgressUnits]; split_ifs <;> omega)

prove_correct classifySentimentCode by
  velvet_vcgen [classifySentimentCode]
  all_goals (dsimp [Pure.classifySentimentCode]; split_ifs <;> omega)
