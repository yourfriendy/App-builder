<?php
// Example backend: PHP + SQLite. Build it with the PHP add-on.
$db = new PDO('sqlite:' . (getenv('APP_DATA_DIR') ?: '.') . '/notes.db');
$db->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);
$db->exec('CREATE TABLE IF NOT EXISTS notes (id INTEGER PRIMARY KEY, text TEXT)');
if ($_SERVER['REQUEST_METHOD'] === 'POST' && ($_POST['text'] ?? '') !== '') {
    $db->prepare('INSERT INTO notes (text) VALUES (?)')->execute([$_POST['text']]);
    header('Location: /');
    exit;
}
echo "<meta name=viewport content='width=device-width'><h1>PHP notes</h1>";
echo "<form method=post><input name=text required><button>Add</button></form><ul>";
foreach ($db->query('SELECT text FROM notes ORDER BY id DESC') as $row) {
    echo '<li>' . htmlspecialchars($row['text']) . '</li>';
}
echo '</ul>';
