dir | Where-Object { $_.Name.Length -lt 29 } | ForEach-Object { Move-Item $_.FullName -Destination "D:\Photos\Input" }

Get-ChildItem -Exclude "Year_2020_*" | ForEach-Object { Rename-Item $_ -NewName ("Year_2020_" + $_.Name) }