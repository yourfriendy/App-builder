<?php
// Built-in server router: only the app's WebView (which holds the cookie) is served.
$token = getenv('APP_TOKEN');
if ($token !== false && $token !== '' && ($_COOKIE['__app'] ?? '') !== $token) {
    http_response_code(403);
    echo 'Forbidden';
    return true;
}
$root = $_SERVER['DOCUMENT_ROOT'];
$path = parse_url($_SERVER['REQUEST_URI'], PHP_URL_PATH) ?: '/';
$file = realpath($root . $path);
if ($file !== false && str_starts_with($file, realpath($root)) && is_file($file)) {
    return false; // static file or script: let PHP handle it
}
if ($file !== false && is_dir($file) && is_file($file . '/index.php')) {
    return false;
}
if (is_file($root . '/index.php')) { // front controller for pretty URLs
    $_SERVER['SCRIPT_NAME'] = '/index.php';
    chdir($root);
    require $root . '/index.php';
    return true;
}
return false;
