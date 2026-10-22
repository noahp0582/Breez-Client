param([string]$ThumbDir, [string]$Match = 'Spotify', [int]$ParentPid = 0, [int]$Once = 0)
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
$asStream = ([System.IO.WindowsRuntimeStreamExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsStreamForRead' -and $_.GetParameters().Count -eq 1 })[0]
function Await($op, $type) {
	$t = $asTask.MakeGenericMethod($type).Invoke($null, @($op))
	$t.Wait(-1) | Out-Null
	$t.Result
}
[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType = WindowsRuntime]
[void][Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
[void][Windows.Storage.Streams.DataReader, Windows.Storage.Streams, ContentType = WindowsRuntime]
$mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
$lastKey = ''
$thumb = ''
while ($true) {
	try {
		$s = $null
		foreach ($c in $mgr.GetSessions()) { if ($c.SourceAppUserModelId -like "*$Match*") { $s = $c; break } }
		if ($null -eq $s) {
			[Console]::Out.WriteLine('NONE')
		} else {
			$p = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
			$tl = $s.GetTimelineProperties()
			$status = [int]$s.GetPlaybackInfo().PlaybackStatus
			$key = $p.Title + '|' + $p.Artist
			if ($key -ne $lastKey) {
				$lastKey = $key
				$thumb = ''
				try {
					if ($null -ne $p.Thumbnail) {
						$st = Await ($p.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
						$net = $asStream.Invoke($null, @($st))
						$file = Join-Path $ThumbDir ('art-' + [Guid]::NewGuid().ToString('N') + '.img')
						$fs = [System.IO.File]::Create($file)
						$net.CopyTo($fs)
						$fs.Close()
						$thumb = $file
					}
				} catch { $thumb = ''; [Console]::Out.WriteLine('THUMBERR ' + $_.Exception.Message) }
			}
			$clean = { param($x) ($x -replace "[\t\r\n]", ' ') }
			$line = (& $clean $p.Title) + "`t" + (& $clean $p.Artist) + "`t" + $status + "`t" + [int]$tl.Position.TotalMilliseconds + "`t" + [int]$tl.EndTime.TotalMilliseconds + "`t" + $thumb
			[Console]::Out.WriteLine($line)
		}
	} catch {
		[Console]::Out.WriteLine('ERR ' + $_.Exception.Message)
	}
	[Console]::Out.Flush()
	if ($Once -eq 1) { break }
	if ($ParentPid -gt 0 -and -not (Get-Process -Id $ParentPid -ErrorAction SilentlyContinue)) { break } # the game closed
	Start-Sleep -Milliseconds 1000
}
