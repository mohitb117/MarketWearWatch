import «bipolarGaugeMath.types»

private def clampInputs : List Int :=
  [-1000, -501, -500, -499, -250, -1, 0, 1, 250, 499, 500, 501, 900, 1000] ++
    (List.range 41 |>.map fun i => (Int.ofNat i - 20) * 37)

private def sentimentInputs : List Int :=
  [-1000, -100, -25, -6, -5, -4, -1, 0, 1, 4, 5, 6, 25, 100, 1000] ++
    (List.range 21 |>.map fun i => Int.ofNat i - 10)

private def jsonPair (x y : Int) : String :=
  s!"\{\"input\": {x}, \"expected\": {y}}"

def main : IO Unit := do
  let clampEntries := clampInputs.map fun x => jsonPair x (Pure.clampProgressUnits x)
  let sentimentEntries := sentimentInputs.map fun x => jsonPair x (Pure.classifySentimentCode x)
  let clampJson := String.intercalate ",\n    " clampEntries
  let sentimentJson := String.intercalate ",\n    " sentimentEntries
  IO.println s!"\{\n  \"source\": \"Lean 4 Pure.clampProgressUnits & Pure.classifySentimentCode\",\n  \"clampProgressUnits\": [\n    {clampJson}\n  ],\n  \"classifySentimentCode\": [\n    {sentimentJson}\n  ]\n}"
