<?php
// Router for PHP's built-in server: access control, admin console API, database setup.
$token = (string) getenv('APP_TOKEN');
$settings = json_decode((string) getenv('APP_SETTINGS'), true) ?: [];
$data = (string) getenv('APP_DATA_DIR');
$root = $_SERVER['DOCUMENT_ROOT'];
$path = parse_url($_SERVER['REQUEST_URI'], PHP_URL_PATH) ?: '/';

function password_stored($data, $settings) {
    return is_file("$data/admin.hash") ? trim(file_get_contents("$data/admin.hash")) : ($settings['adminHash'] ?? '');
}
function recent_failures($data) {
    $f = is_file("$data/failures") ? array_map('intval', file("$data/failures")) : [];
    return array_values(array_filter($f, fn($t) => time() - $t < 60));
}
function check_password($password, $data, $settings) {
    $fail = recent_failures($data);
    $parts = explode('$', password_stored($data, $settings));
    if (count($fail) >= 8 || count($parts) !== 4) return false;
    $ok = hash_equals($parts[3], hash_pbkdf2('sha256', (string) $password, hex2bin($parts[2]), (int) $parts[1], 64));
    if (!$ok) { $fail[] = time(); file_put_contents("$data/failures", implode("\n", $fail)); }
    return $ok;
}
function set_password($password, $data) {
    $salt = random_bytes(16);
    file_put_contents("$data/admin.hash", 'pbkdf2$60000$' . bin2hex($salt) . '$' . hash_pbkdf2('sha256', $password, $salt, 60000, 64));
}
function reply($obj, $status = 200) {
    http_response_code($status);
    header('Content-Type: application/json');
    header('Cache-Control: no-store');
    echo json_encode($obj, JSON_INVALID_UTF8_SUBSTITUTE);
    return true;
}

// ---- who is calling: the app (cookie) or, with Wi-Fi access on, someone with the password
$isApp = $token !== '' && ($_COOKIE['__app'] ?? '') === $token;
if (!$isApp) {
    $lan = !empty($settings['lan']);
    if (!($lan && isset($_SERVER['PHP_AUTH_PW']) && check_password($_SERVER['PHP_AUTH_PW'], $data, $settings))) {
        http_response_code($lan ? 401 : 403);
        if ($lan) header('WWW-Authenticate: Basic realm="admin"');
        echo 'Forbidden';
        return true;
    }
}

// ---- database and environment
$db = "$data/app.db";
putenv("APP_DB=$db");
foreach (preg_split('/\R/', $settings['envVars'] ?? '') as $line) {
    $line = trim($line);
    if ($line !== '' && $line[0] !== '#' && str_contains($line, '=')) {
        [$k, $v] = explode('=', $line, 2);
        putenv("$k=$v");
        $_ENV[$k] = $v;
    }
}
$site = is_dir("$root/server") ? $root : dirname($root);
foreach (["$root/schema.sql", "$root/server/schema.sql"] as $schema) {
    if (is_file($schema) && (!is_file($db) || filemtime($schema) > filemtime($db))) {
        (new SQLite3($db))->exec(file_get_contents($schema));
        touch($db);
        break;
    }
}

// ---- admin console
if ($path === '/__admin' || str_starts_with($path, '/__admin/')) {
    if (($settings['adminConsole'] ?? true) === false) return reply(['error' => 'The admin console is switched off'], 404);
    if ($path === '/__admin' || $path === '/__admin/') {
        header('Content-Type: text/html; charset=utf-8');
        readfile($settings['adminPage']);
        return true;
    }
    $action = basename($path);
    $hash = password_stored($data, $settings);
    if ($action === 'state') return reply(['passwordSet' => $hash !== '', 'canSetup' => $isApp]);
    $body = json_decode(file_get_contents('php://input') ?: '{}', true) ?: [];
    $sessions = is_file("$data/sessions") ? file("$data/sessions", FILE_IGNORE_NEW_LINES) : [];
    $login = function () use (&$sessions, $data) {
        $s = bin2hex(random_bytes(24));
        $sessions[] = $s;
        file_put_contents("$data/sessions", implode("\n", array_slice($sessions, -10)));
        return reply(['session' => $s]);
    };
    if ($action === 'setup') {
        if ($hash !== '' || !$isApp) return reply(['error' => 'A password is already set'], 403);
        if (strlen($body['password'] ?? '') < 8) return reply(['error' => 'Use at least 8 characters']);
        set_password($body['password'], $data);
        return $login();
    }
    if ($action === 'login') {
        if (count(recent_failures($data)) >= 8) return reply(['error' => 'Too many attempts, wait a minute'], 429);
        return check_password($body['password'] ?? '', $data, $settings) ? $login() : reply(['error' => 'Wrong password']);
    }
    if (!in_array($_SERVER['HTTP_X_ADMIN_SESSION'] ?? '-', $sessions, true)) return reply(['error' => 'Log in first'], 401);
    if ($action === 'info') {
        $tables = [];
        $r = (new SQLite3($db))->query("SELECT name FROM sqlite_master WHERE type='table'");
        while ($row = $r->fetchArray(SQLITE3_NUM)) $tables[] = $row[0];
        return reply(['runtime' => 'php ' . PHP_VERSION, 'port' => $settings['port'] ?? null, 'lan' => !empty($settings['lan']), 'database' => $db, 'tables' => $tables]);
    }
    if ($action === 'sql') {
        try {
            $c = new SQLite3($db);
            $c->enableExceptions(true);
            $sql = $body['sql'] ?? '';
            $st = $c->prepare($sql);
            if ($st === false) return reply(['error' => $c->lastErrorMsg()]);
            $r = $st->execute();
            $columns = [];
            for ($i = 0; $i < $r->numColumns(); $i++) $columns[] = $r->columnName($i);
            $rows = [];
            while ($columns && count($rows) < 500 && ($row = $r->fetchArray(SQLITE3_NUM))) $rows[] = $row;
            return reply(['columns' => $columns, 'rows' => $rows, 'changes' => $columns ? 0 : $c->changes()]);
        } catch (Throwable $e) {
            return reply(['error' => $e->getMessage()]);
        }
    }
    if ($action === 'logs') return reply(['lines' => is_file("$data/requests.log") ? array_slice(file("$data/requests.log", FILE_IGNORE_NEW_LINES), -200) : []]);
    if ($action === 'tests') {
        foreach (["$root/tests.json", "$root/server/tests.json"] as $t) if (is_file($t)) return reply(['tests' => json_decode(file_get_contents($t), true) ?: []]);
        return reply(['tests' => []]);
    }
    if ($action === 'password') {
        if (strlen($body['password'] ?? '') < 8) return reply(['error' => 'Use at least 8 characters']);
        set_password($body['password'], $data);
        return reply(new stdClass());
    }
    if ($action === 'backup') {
        header('Content-Type: application/octet-stream');
        readfile($db);
        return true;
    }
    return reply(['error' => 'Unknown action'], 404);
}

// ---- the project itself (never hand out its database, schema, tests or hidden files)
if (preg_match('~(^|/)\.|\.(sql|db|sqlite)$|(^|/)tests\.json$~i', $path)) {
    http_response_code(404);
    echo 'Not found';
    return true;
}
if (is_file("$data/requests.log") && filesize("$data/requests.log") > 100000) unlink("$data/requests.log");
file_put_contents("$data/requests.log", date('H:i:s') . ' ' . $_SERVER['REQUEST_METHOD'] . " $path\n", FILE_APPEND);
$file = realpath($root . $path);
if ($file !== false && str_starts_with($file, realpath($root)) && is_file($file)) return false;
if ($file !== false && is_dir($file) && is_file($file . '/index.php')) return false;
if (is_file($root . '/index.php')) {
    $_SERVER['SCRIPT_NAME'] = '/index.php';
    chdir($root);
    require $root . '/index.php';
    return true;
}
return false;
