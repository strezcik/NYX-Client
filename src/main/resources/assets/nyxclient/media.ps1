param([int]$game, [string]$from = 'spotify')
$music = 'Spotify|Apple.?Music|AppleInc|iTunes|TIDAL|Deezer|YouTube.?Music|Amazon.?Music|Qobuz|SoundCloud|ZuneMusic|foobar|MusicBee|AIMP|Winamp'
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$asTask = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.IsGenericMethod -and $_.GetParameters().Count -eq 1 } | Select-Object -First 1
$asStream = [System.IO.WindowsRuntimeStreamExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsStreamForRead' -and $_.GetParameters().Count -eq 1 } | Select-Object -First 1
function Wait($operation, $type) {
    $task = $asTask.MakeGenericMethod($type).Invoke($null, @($operation))
    if (-not $task.Wait(5000)) { throw 'timeout' }
    $task.Result
}
$managerType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
$mediaType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType = WindowsRuntime]
$streamType = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
$manager = Wait ($managerType::RequestAsync()) $managerType
# [Console]::In would wait for a line even when asked not to.
$keys = New-Object System.IO.StreamReader([Console]::OpenStandardInput())
$commands = $keys.ReadLineAsync()
$last = ''
$song = ''
$covered = ''
$tries = 0
while ($true) {
    if (-not (Get-Process -Id $game -ErrorAction SilentlyContinue)) { exit }
    try {
        $sessions = @($manager.GetSessions() | Where-Object { $from -eq 'all' -or $_.SourceAppUserModelId -match $(if ($from -eq 'apps') { $music } else { 'Spotify' }) } | Sort-Object { $_.SourceAppUserModelId -notmatch 'Spotify' })
        # What plays wins, Spotify first.
        $session = $sessions | Where-Object { $_.GetPlaybackInfo().PlaybackStatus.ToString() -eq 'Playing' } | Select-Object -First 1
        if (-not $session) { $session = $sessions | Select-Object -First 1 }
        if ($commands.IsCompleted) {
            if ($null -eq $commands.Result) { exit }
            if ($commands.Result -like 'from *') { $from = $commands.Result.Substring(5) }
            elseif ($session) {
                switch ($commands.Result) {
                    'next' { [void](Wait ($session.TrySkipNextAsync()) ([bool])) }
                    'previous' { [void](Wait ($session.TrySkipPreviousAsync()) ([bool])) }
                    'playpause' { [void](Wait ($session.TryTogglePlayPauseAsync()) ([bool])) }
                }
                # So the answer shows right away and not a second later.
                Start-Sleep -Milliseconds 200
            }
            $commands = $keys.ReadLineAsync()
        }
        if (-not $session) { $line = '{}'; $song = ''; $covered = '' }
        else {
            $media = Wait ($session.TryGetMediaPropertiesAsync()) $mediaType
            $time = $session.GetTimelineProperties()
            $playing = $session.GetPlaybackInfo().PlaybackStatus.ToString() -eq 'Playing'
            $position = $time.Position
            # Windows only notes the position now and then.
            if ($playing -and $time.LastUpdatedTime.Year -gt 2000) { $position += [DateTimeOffset]::Now - $time.LastUpdatedTime }
            $now = "$($media.Title)|$($media.Artist)"
            if ($now -ne $song) { $song = $now; $tries = 0 }
            $out = [ordered]@{ title = "$($media.Title)"; artist = "$($media.Artist)"; position = [long]$position.TotalMilliseconds; length = [long]$time.EndTime.TotalMilliseconds; playing = $playing; spotify = $session.SourceAppUserModelId -match 'Spotify' }
            if ($covered -ne $song -and $tries -lt 6 -and $media.Thumbnail) {
                $tries++
                try {
                    $source = $asStream.Invoke($null, @((Wait ($media.Thumbnail.OpenReadAsync()) $streamType)))
                    $memory = New-Object System.IO.MemoryStream
                    $source.CopyTo($memory)
                    $source.Dispose()
                    if ($memory.Length -gt 0 -and $memory.Length -lt 2MB) { $out.cover = [Convert]::ToBase64String($memory.ToArray()); $covered = $song }
                } catch { }
            }
            $line = $out | ConvertTo-Json -Compress
            $key = "$song|$playing|$([long]($position.TotalSeconds / 5))|$($out.Contains('cover'))"
        }
        if ($line -eq '{}') { $key = '{}' }
        if ($key -ne $last) { $last = $key; [Console]::Out.WriteLine($line); [Console]::Out.Flush() }
    } catch { }
    for ($i = 0; $i -lt 8 -and -not $commands.IsCompleted; $i++) { Start-Sleep -Milliseconds 120 }
}
