import «bipolarGaugeMath.test.def»

prove_correct spotClampNeutral by
  velvet_vcgen [spotClampNeutral]
  all_goals (dsimp [Pure.spotClampNeutral]; have := clampProgressUnits_spec 0; omega)

prove_correct spotClampUpperBound by
  velvet_vcgen [spotClampUpperBound]
  all_goals (dsimp [Pure.spotClampUpperBound]; have := clampProgressUnits_spec 900; omega)

prove_correct spotSentimentBullish by
  velvet_vcgen [spotSentimentBullish]
  all_goals (dsimp [Pure.spotSentimentBullish]; have := classifySentimentCode_spec 25; omega)
