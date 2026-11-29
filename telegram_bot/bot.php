<?php
/**
 * AgroVetBozor — Telegram Bot + Online Do'kon API (PHP 7.4+)
 *
 * - Ma'lumotlar bazasisiz: barcha ma'lumotlar `bot_data/*.json` fayllarda saqlanadi.
 * - Webhook'ni o'zingiz qo'lda o'rnatasiz (webhook secret va alohida webhook.php talab qilinmaydi):
 *   https://api.telegram.org/bot<TOKEN>/setWebhook?url=https://SAYTINGIZ.UZ/bot.php
 */

declare(strict_types=1);

// ===================== SOZLAMALAR =====================
// O'zingizning Telegram bot tokeningiz va Admin Telegram ID raqamingizni shu yerga kiriting
// (yoki hosting environment variable orqali bering):
$BOT_TOKEN     = getenv('TELEGRAM_BOT_TOKEN') ?: 'BU_YERGA_BOT_TOKEN_YOZING';
$ADMIN_CHAT_ID = getenv('ADMIN_CHAT_ID') ?: 'BU_YERGA_ADMIN_ID_YOZING';
$DATA_DIR      = __DIR__ . '/bot_data';
$CODE_TTL_SEC  = 600; // 6 xonali kod 10 daqiqa amal qiladi
// ======================================================

date_default_timezone_set('Asia/Tashkent');

if (!is_dir($DATA_DIR)) {
    @mkdir($DATA_DIR, 0755, true);
}

// Data papkasini brauzerdan to'g'ridan-to'g'ri ochishdan himoyalash (.htaccess)
$htaccessPath = $DATA_DIR . '/.htaccess';
if (!file_exists($htaccessPath)) {
    @file_put_contents(
        $htaccessPath,
        "<IfModule mod_authz_core.c>\nRequire all denied\n</IfModule>\n<IfModule !mod_authz_core.c>\nDeny from all\n</IfModule>\n"
    );
}

// ======================================================
// JSON FAYL YORDAMCHI FUNKSIYALARI (LOCKING BILAN)
// ======================================================
function json_path(string $name): string
{
    global $DATA_DIR;
    return $DATA_DIR . '/' . $name . '.json';
}

function read_json(string $name, $default = [])
{
    $path = json_path($name);
    if (!file_exists($path)) {
        return $default;
    }
    $fp = @fopen($path, 'rb');
    if (!$fp) {
        return $default;
    }
    flock($fp, LOCK_SH);
    $raw = stream_get_contents($fp);
    flock($fp, LOCK_UN);
    fclose($fp);

    $decoded = json_decode((string)$raw, true);
    return is_array($decoded) ? $decoded : $default;
}

function write_json(string $name, $data): bool
{
    $path = json_path($name);
    $fp = @fopen($path, 'cb+');
    if (!$fp) {
        return false;
    }
    flock($fp, LOCK_EX);
    ftruncate($fp, 0);
    rewind($fp);
    $ok = fwrite($fp, json_encode($data, JSON_UNESCAPED_UNICODE | JSON_PRETTY_PRINT));
    fflush($fp);
    flock($fp, LOCK_UN);
    fclose($fp);
    return $ok !== false;
}

function h(string $text): string
{
    return htmlspecialchars($text, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}

function send_json_response(array $payload, int $statusCode = 200): void
{
    http_response_code($statusCode);
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode($payload, JSON_UNESCAPED_UNICODE);
    exit;
}

// ======================================================
// TELEGRAM API CHAQIRUVLARI
// ======================================================
function tg_request(string $method, array $params = []): array
{
    global $BOT_TOKEN;
    if ($BOT_TOKEN === '' || $BOT_TOKEN === 'BU_YERGA_BOT_TOKEN_YOZING') {
        return ['ok' => false, 'description' => 'BOT_TOKEN sozlanmagan'];
    }

    $url = "https://api.telegram.org/bot{$BOT_TOKEN}/{$method}";
    $ch = curl_init($url);
    curl_setopt_array($ch, [
        CURLOPT_RETURNTRANSFER => true,
        CURLOPT_POST           => true,
        CURLOPT_HTTPHEADER     => ['Content-Type: application/json'],
        CURLOPT_POSTFIELDS     => json_encode($params, JSON_UNESCAPED_UNICODE),
        CURLOPT_CONNECTTIMEOUT => 8,
        CURLOPT_TIMEOUT        => 20,
    ]);
    $response = curl_exec($ch);
    $err = curl_error($ch);
    curl_close($ch);

    if ($response === false) {
        return ['ok' => false, 'description' => $err ?: 'Network error'];
    }
    $decoded = json_decode($response, true);
    return is_array($decoded) ? $decoded : ['ok' => false, 'description' => 'Invalid JSON'];
}

function tg_send_message($chatId, string $htmlText, ?array $replyMarkup = null): array
{
    $params = [
        'chat_id'                  => $chatId,
        'text'                     => $htmlText,
        'parse_mode'               => 'HTML',
        'disable_web_page_preview' => true,
    ];
    if ($replyMarkup !== null) {
        $params['reply_markup'] = $replyMarkup;
    }
    return tg_request('sendMessage', $params);
}

// ======================================================
// FOYDALANUVCHI VA STATISTIKA FUNKSIYALARI
// ======================================================
function is_admin_chat($chatId): bool
{
    global $ADMIN_CHAT_ID;
    return (string)$chatId !== '' && (string)$chatId === (string)$ADMIN_CHAT_ID;
}

function record_user_visit(array $tgUser): array
{
    $users = read_json('users', []);
    $chatId = (string)($tgUser['id'] ?? '');
    $now = time();

    if ($chatId === '') {
        return [];
    }

    $existing = $users[$chatId] ?? null;
    $isNew = ($existing === null);

    $users[$chatId] = [
        'chat_id'      => $chatId,
        'first_name'   => (string)($tgUser['first_name'] ?? 'Foydalanuvchi'),
        'last_name'    => (string)($tgUser['last_name'] ?? ''),
        'username'     => (string)($tgUser['username'] ?? ''),
        'joined_at'    => $isNew ? $now : (int)($existing['joined_at'] ?? $now),
        'last_seen_at' => $now,
        'status'       => 'active',
        'left_at'      => null,
    ];
    write_json('users', $users);

    // Kunlik tashriflar statistikasi
    $stats = read_json('stats', ['daily' => []]);
    $todayKey = date('Y-m-d', $now);
    if (!isset($stats['daily'][$todayKey])) {
        $stats['daily'][$todayKey] = ['entered_ids' => [], 'left_ids' => []];
    }
    if (!in_array($chatId, $stats['daily'][$todayKey]['entered_ids'], true)) {
        $stats['daily'][$todayKey]['entered_ids'][] = $chatId;
    }
    write_json('stats', $stats);

    return $users[$chatId];
}

function mark_user_left(string $chatId): void
{
    $users = read_json('users', []);
    $now = time();
    if (isset($users[$chatId])) {
        $users[$chatId]['status'] = 'left';
        $users[$chatId]['left_at'] = $now;
        write_json('users', $users);
    }

    $stats = read_json('stats', ['daily' => []]);
    $todayKey = date('Y-m-d', $now);
    if (!isset($stats['daily'][$todayKey])) {
        $stats['daily'][$todayKey] = ['entered_ids' => [], 'left_ids' => []];
    }
    if (!in_array($chatId, $stats['daily'][$todayKey]['left_ids'], true)) {
        $stats['daily'][$todayKey]['left_ids'][] = $chatId;
    }
    write_json('stats', $stats);
}

function compute_bot_statistics(): array
{
    $users = read_json('users', []);
    $stats = read_json('stats', ['daily' => []]);
    $now = time();

    $todayStr = date('Y-m-d', $now);
    $weekCutoff = strtotime('-6 days', strtotime($todayStr));
    $monthCutoff = strtotime('-29 days', strtotime($todayStr));

    $dailyEntered = [];
    $dailyLeft = [];
    $weeklyEntered = [];
    $weeklyLeft = [];
    $monthlyEntered = [];
    $monthlyLeft = [];

    foreach (($stats['daily'] ?? []) as $dayKey => $dayData) {
        $dayTs = strtotime($dayKey);
        if ($dayTs === false) {
            continue;
        }
        $ent = $dayData['entered_ids'] ?? [];
        $lft = $dayData['left_ids'] ?? [];

        if ($dayKey === $todayStr) {
            $dailyEntered = array_unique(array_merge($dailyEntered, $ent));
            $dailyLeft = array_unique(array_merge($dailyLeft, $lft));
        }
        if ($dayTs >= $weekCutoff) {
            $weeklyEntered = array_unique(array_merge($weeklyEntered, $ent));
            $weeklyLeft = array_unique(array_merge($weeklyLeft, $lft));
        }
        if ($dayTs >= $monthCutoff) {
            $monthlyEntered = array_unique(array_merge($monthlyEntered, $ent));
            $monthlyLeft = array_unique(array_merge($monthlyLeft, $lft));
        }
    }

    $totalUsers = count($users);
    $activeUsers = 0;
    $leftUsers = 0;
    foreach ($users as $u) {
        if (($u['status'] ?? 'active') === 'active') {
            $activeUsers++;
        } else {
            $leftUsers++;
        }
    }

    return [
        'daily_entered'   => count($dailyEntered),
        'daily_left'      => count($dailyLeft),
        'weekly_entered'  => count($weeklyEntered),
        'weekly_left'     => count($weeklyLeft),
        'monthly_entered' => count($monthlyEntered),
        'monthly_left'    => count($monthlyLeft),
        'total_users'     => $totalUsers,
        'active_users'    => $activeUsers,
        'left_users'      => $leftUsers,
    ];
}

// ======================================================
// 6 XONALI TASDIQLASH KODI
// ======================================================
function issue_verification_code(array $user): string
{
    global $CODE_TTL_SEC;
    $codes = read_json('codes', []);
    $now = time();

    // Muddati o'tgan kodlarni tozalash
    foreach ($codes as $k => $entry) {
        if ((int)($entry['expires_at'] ?? 0) < $now) {
            unset($codes[$k]);
        }
    }

    // Bir foydalanuvchi uchun eski kodlarni bekor qilish
    $chatId = (string)$user['chat_id'];
    foreach ($codes as $k => $entry) {
        if ((string)($entry['chat_id'] ?? '') === $chatId) {
            unset($codes[$k]);
        }
    }

    do {
        $code = (string)random_int(100000, 999999);
    } while (isset($codes[$code]));

    $fullName = trim(($user['first_name'] ?? '') . ' ' . ($user['last_name'] ?? ''));
    if ($fullName === '') {
        $fullName = 'AgroVet Mijoz';
    }

    $codes[$code] = [
        'code'       => $code,
        'chat_id'    => $chatId,
        'full_name'  => $fullName,
        'username'   => (string)($user['username'] ?? ''),
        'created_at' => $now,
        'expires_at' => $now + $CODE_TTL_SEC,
    ];
    write_json('codes', $codes);

    return $code;
}

// ======================================================
// BOSHLANG'ICH MAHSULOTLAR KATALOGI (PRODUCTS.JSON)
// ======================================================
function ensure_initial_products(): array
{
    $products = read_json('products', null);
    if (is_array($products) && count($products) > 0) {
        return $products;
    }

    $seed = [
        [
            'id'           => 'agro_tomato_f1',
            'name'         => "Pomidor Pink Paradise F1 — Issiqxona elita urug'i",
            'shortSpec'    => "1000 dona • Yaponiya seleksiyasi",
            'categoryId'   => 'seeds',
            'priceSum'     => 245000,
            'oldPriceSum'  => 310000,
            'rating'       => 4.9,
            'reviewCount'  => 342,
            'stockCount'   => 28,
            'sellerName'   => 'Vodiy Agro Elita',
            'unitLabel'    => '1000 dona paket',
            'origin'       => 'Yaponiya (Sakata)',
            'season'       => 'Bahor / Kuz issiqxonasi',
            'description'  => "Kasalliklarga yuqori chidamli, pushti rangli, shirin F1 gibrid pomidor urug'lari.",
            'usageTips'    => "Tuproq harorati +20°C bo'lishi tavsiya etiladi.",
            'badge'        => 'HIT',
            'visualStyle'  => 'SEEDS_PACK',
            'isFlashDeal'  => true,
        ],
        [
            'id'           => 'agro_biohumus_pro',
            'name'         => "BioGumus Pro+ Organik suyuq o'g'it konsentrati",
            'shortSpec'    => '5 litr • 100% tabiiy mikroelementlar',
            'categoryId'   => 'fertilizers',
            'priceSum'     => 135000,
            'oldPriceSum'  => 175000,
            'rating'       => 4.9,
            'reviewCount'  => 218,
            'stockCount'   => 45,
            'sellerName'   => 'EcoZamin Lab',
            'unitLabel'    => '5 L kanistr',
            'origin'       => "O'zbekiston, Toshkent",
            'season'       => 'Barcha mavsumlar',
            'description'  => "Ildiz tizimini 2 barobar tez rivojlantiruvchi organik bio-eliksir.",
            'usageTips'    => '10 litr suvga 50 ml aralashtirib har 12 kunda bering.',
            'badge'        => 'EKO',
            'visualStyle'  => 'FERTILIZER_BOTTLE',
            'isFlashDeal'  => true,
        ],
        [
            'id'           => 'vet_introvit_pro',
            'name'         => 'Introvit A+D3+E — Chorva va parrandalar uchun vitamin kompleksi',
            'shortSpec'    => '100 ml flakon • Immunitet va vazn oshiruvchi',
            'categoryId'   => 'veterinary',
            'priceSum'     => 92000,
            'oldPriceSum'  => 115000,
            'rating'       => 5.0,
            'reviewCount'  => 184,
            'stockCount'   => 36,
            'sellerName'   => 'AgroVet Pharma',
            'unitLabel'    => '100 ml shisha flakon',
            'origin'       => 'Niderlandiya (Interchemie)',
            'season'       => 'Yil davomida',
            'description'  => "Qoramol, qo'y-echki va parrandalarda immunitetni mustahkamlovchi, mahsuldorlikni oshiruvchi kompleks vitamin.",
            'usageTips'    => 'Veterinar shifokor ko‘rsatmasi bo‘yicha 100 kg vaznga 2-3 ml miqdorda.',
            'badge'        => 'VET HIT',
            'visualStyle'  => 'FERTILIZER_BOTTLE',
            'isFlashDeal'  => true,
        ],
        [
            'id'           => 'agro_cordless_shears',
            'name'         => "AgroCut 36V Akkumulyatorli bog' qaychisi (Titan tig')",
            'shortSpec'    => '2 ta batareya • 35 mm gacha shox kesadi',
            'categoryId'   => 'tools',
            'priceSum'     => 890000,
            'oldPriceSum'  => 1190000,
            'rating'       => 4.8,
            'reviewCount'  => 164,
            'stockCount'   => 9,
            'sellerName'   => 'TechFermer Official',
            'unitLabel'    => "Keysdagi to'plam",
            'origin'       => 'Germaniya / Koreya',
            'season'       => 'Qishki va bahorgi butash',
            'description'  => "SK5 po'lat tig'li professional akkumulyatorli bog' qaychisi.",
            'usageTips'    => "Ishlatishdan keyin tig'larni moylab tozalang.",
            'badge'        => '-25%',
            'visualStyle'  => 'TOOLS_SHEARS',
            'isFlashDeal'  => false,
        ],
        [
            'id'           => 'agro_drip_kit_100',
            'name'         => "SmartDrip 200m Tomchilatib sug'orish tayyor to'plami",
            'shortSpec'    => 'Filtr + bosim rostlagich + 200m lenta',
            'categoryId'   => 'irrigation',
            'priceSum'     => 420000,
            'oldPriceSum'  => 520000,
            'rating'       => 4.9,
            'reviewCount'  => 195,
            'stockCount'   => 16,
            'sellerName'   => 'SuvTejam Agro',
            'unitLabel'    => "200 m to'plam",
            'origin'       => 'Turkiya',
            'season'       => "Yozgi sug'orish",
            'description'  => "Suvni 65% gacha tejaydigan tayyor tomchilatib sug'orish tizimi.",
            'usageTips'    => 'Diskli filtrni har 2 haftada yuvib turing.',
            'badge'        => 'TOP',
            'visualStyle'  => 'DRIP_IRRIGATION_3D',
            'isFlashDeal'  => false,
        ],
        [
            'id'           => 'agro_apple_sapling',
            'name'         => "Gala Red & Fuji — Pakana bog' olma ko'chati",
            'shortSpec'    => '2 yillik payvand • 2-yildan hosil beradi',
            'categoryId'   => 'saplings',
            'priceSum'     => 48000,
            'oldPriceSum'  => 62000,
            'rating'       => 5.0,
            'reviewCount'  => 412,
            'stockCount'   => 140,
            'sellerName'   => "Quva Bog'lari",
            'unitLabel'    => "1 tup ko'chat",
            'origin'       => "Farg'ona, Quva",
            'season'       => 'Bahor / Kuz ekish',
            'description'  => "Sertifikatlangan, intensiv bog'lar uchun hosildor olma ko'chati.",
            'usageTips'    => 'Ekish chuqurligi 50x50 sm.',
            'badge'        => '5.0★',
            'visualStyle'  => 'APPLE_SAPLING_3D',
            'isFlashDeal'  => false,
        ],
    ];

    write_json('products', $seed);
    return $seed;
}

// ======================================================
// SESSIYA TEKSHIRUVI (ILOVA UCHUN)
// ======================================================
function get_bearer_token(): string
{
    $header = $_SERVER['HTTP_AUTHORIZATION']
        ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION']
        ?? $_SERVER['HTTP_X_SESSION_TOKEN']
        ?? '';

    if ($header === '' && function_exists('getallheaders')) {
        $headers = getallheaders();
        if (is_array($headers)) {
            foreach ($headers as $k => $v) {
                $lk = strtolower((string)$k);
                if ($lk === 'authorization' || $lk === 'x-session-token') {
                    $header = (string)$v;
                    break;
                }
            }
        }
    }

    if (stripos($header, 'Bearer ') === 0) {
        return trim(substr($header, 7));
    }
    return trim((string)$header);
}

function require_app_session(): array
{
    $token = get_bearer_token();
    if ($token === '') {
        send_json_response(['ok' => false, 'error' => 'Avtorizatsiya talab qilinadi'], 401);
    }
    $sessions = read_json('sessions', []);
    if (!isset($sessions[$token])) {
        send_json_response(['ok' => false, 'error' => 'Sessiya yaroqsiz yoki eskirgan'], 401);
    }
    $session = $sessions[$token];
    if ((int)($session['expires_at'] ?? 0) < time()) {
        unset($sessions[$token]);
        write_json('sessions', $sessions);
        send_json_response(['ok' => false, 'error' => 'Sessiya muddati tugagan'], 401);
    }
    return $session;
}

function require_admin_session(): array
{
    $session = require_app_session();
    if (empty($session['is_admin']) || !is_admin_chat($session['chat_id'] ?? '')) {
        send_json_response(['ok' => false, 'error' => 'Faqat Direktor uchun ruxsat etilgan'], 403);
    }
    return $session;
}

// ======================================================
// ANDROID ILOVA API ROUTERI (?action=...)
// ======================================================
if (isset($_GET['action'])) {
    $action = (string)$_GET['action'];
    $rawBody = file_get_contents('php://input');
    $body = json_decode((string)$rawBody, true);
    if (!is_array($body)) {
        $body = [];
    }

    switch ($action) {
        case 'ping':
            send_json_response([
                'ok'      => true,
                'app'     => 'AgroVetBozor',
                'php'     => PHP_VERSION,
                'time'    => date('c'),
                'adminOk' => ($ADMIN_CHAT_ID !== '' && $ADMIN_CHAT_ID !== 'BU_YERGA_ADMIN_ID_YOZING'),
            ]);
            break;

        case 'verify_code':
            $code = trim((string)($body['code'] ?? $_GET['code'] ?? ''));
            if (!preg_match('/^\d{6}$/', $code)) {
                send_json_response(['ok' => false, 'error' => '6 xonali kodni to‘g‘ri kiriting'], 400);
            }

            $codes = read_json('codes', []);
            $now = time();
            if (!isset($codes[$code])) {
                send_json_response(['ok' => false, 'error' => 'Kod noto‘g‘ri yoki allaqachon ishlatilgan'], 401);
            }

            $entry = $codes[$code];
            if ((int)($entry['expires_at'] ?? 0) < $now) {
                unset($codes[$code]);
                write_json('codes', $codes);
                send_json_response(['ok' => false, 'error' => 'Kod muddati tugagan. Botdan yangi kod oling'], 401);
            }

            // Bir martalik kodni o'chirish
            unset($codes[$code]);
            write_json('codes', $codes);

            $chatId = (string)$entry['chat_id'];
            $isAdmin = is_admin_chat($chatId);

            // Sessiya tokeni yaratish (30 kun)
            $sessions = read_json('sessions', []);
            $token = bin2hex(random_bytes(32));
            $sessions[$token] = [
                'chat_id'    => $chatId,
                'full_name'  => $entry['full_name'],
                'username'   => $entry['username'],
                'is_admin'   => $isAdmin,
                'created_at' => $now,
                'expires_at' => $now + (30 * 86400),
            ];
            write_json('sessions', $sessions);

            send_json_response([
                'ok'    => true,
                'token' => $token,
                'user'  => [
                    'telegramId' => $chatId,
                    'fullName'   => $entry['full_name'],
                    'username'   => $entry['username'],
                    'isAdmin'    => $isAdmin,
                ],
            ]);
            break;

        case 'products':
            $products = ensure_initial_products();
            send_json_response([
                'ok'       => true,
                'products' => array_values($products),
            ]);
            break;

        case 'admin_save_product':
            require_admin_session();
            $products = ensure_initial_products();
            $id = trim((string)($body['id'] ?? ''));
            $name = trim((string)($body['name'] ?? ''));
            $priceSum = (int)($body['priceSum'] ?? 0);

            if ($name === '' || $priceSum <= 0) {
                send_json_response(['ok' => false, 'error' => 'Mahsulot nomi va narxi majburiy'], 400);
            }
            if ($id === '') {
                $id = 'prod_' . bin2hex(random_bytes(5));
            }

            $newItem = [
                'id'           => $id,
                'name'         => $name,
                'shortSpec'    => trim((string)($body['shortSpec'] ?? "Yangi qo'shilgan mahsulot")),
                'categoryId'   => trim((string)($body['categoryId'] ?? 'veterinary')),
                'priceSum'     => $priceSum,
                'oldPriceSum'  => isset($body['oldPriceSum']) && (int)$body['oldPriceSum'] > $priceSum ? (int)$body['oldPriceSum'] : null,
                'rating'       => (float)($body['rating'] ?? 5.0),
                'reviewCount'  => (int)($body['reviewCount'] ?? 1),
                'stockCount'   => max(0, (int)($body['stockCount'] ?? 20)),
                'sellerName'   => trim((string)($body['sellerName'] ?? 'AgroVetBozor Rasmiy')),
                'unitLabel'    => trim((string)($body['unitLabel'] ?? '1 dona')),
                'origin'       => trim((string)($body['origin'] ?? "O'zbekiston")),
                'season'       => trim((string)($body['season'] ?? 'Barcha mavsumlar')),
                'description'  => trim((string)($body['description'] ?? $name)),
                'usageTips'    => trim((string)($body['usageTips'] ?? "Mutaxassis tavsiyasi bilan qo'llang.")),
                'badge'        => trim((string)($body['badge'] ?? 'YANGI')),
                'visualStyle'  => trim((string)($body['visualStyle'] ?? 'FERTILIZER_BOTTLE')),
                'isFlashDeal'  => !empty($body['isFlashDeal']),
            ];

            $updated = false;
            foreach ($products as $idx => $p) {
                if (($p['id'] ?? '') === $id) {
                    $products[$idx] = $newItem;
                    $updated = true;
                    break;
                }
            }
            if (!$updated) {
                array_unshift($products, $newItem);
            }
            write_json('products', array_values($products));

            send_json_response(['ok' => true, 'product' => $newItem]);
            break;

        case 'admin_delete_product':
            require_admin_session();
            $id = trim((string)($body['id'] ?? $_GET['id'] ?? ''));
            $products = ensure_initial_products();
            $filtered = array_values(array_filter($products, static function ($p) use ($id) {
                return ($p['id'] ?? '') !== $id;
            }));
            write_json('products', $filtered);
            send_json_response(['ok' => true]);
            break;

        case 'create_order':
            $session = require_app_session();
            $orders = read_json('orders', []);
            $orderNo = 'AV-' . random_int(100000, 999999);
            $summary = trim((string)($body['itemsSummary'] ?? ''));
            $totalSum = (int)($body['totalSum'] ?? 0);
            $address = trim((string)($body['deliveryAddress'] ?? ''));
            $payment = trim((string)($body['paymentMethod'] ?? 'Admin orqali'));
            $phone = trim((string)($body['customerPhone'] ?? ''));

            if ($summary === '' || $totalSum <= 0) {
                send_json_response(['ok' => false, 'error' => 'Buyurtma tarkibi bo‘sh'], 400);
            }

            $order = [
                'orderNumber'     => $orderNo,
                'telegramId'      => (string)$session['chat_id'],
                'customerName'    => (string)$session['full_name'],
                'customerPhone'   => $phone,
                'itemsSummary'    => $summary,
                'itemCount'       => max(1, (int)($body['itemCount'] ?? 1)),
                'totalSum'        => $totalSum,
                'deliveryAddress' => $address,
                'paymentMethod'   => $payment,
                'status'          => 'Yangi buyurtma',
                'createdAt'       => time() * 1000,
            ];
            array_unshift($orders, $order);
            write_json('orders', $orders);

            // Adminga Telegram orqali xabar yuborish
            if ($ADMIN_CHAT_ID !== '' && $ADMIN_CHAT_ID !== 'BU_YERGA_ADMIN_ID_YOZING') {
                $msg = "🛒 <b>Yangi buyurtma: {$orderNo}</b>\n\n"
                    . "👤 Mijoz: " . h($order['customerName']) . "\n"
                    . "📞 Tel: " . h($phone !== '' ? $phone : 'Ko‘rsatilmagan') . "\n"
                    . "📦 Mahsulotlar: " . h($summary) . "\n"
                    . "💰 Jami: <b>" . number_format($totalSum, 0, '.', ' ') . " so'm</b>\n"
                    . "📍 Manzil: " . h($address) . "\n"
                    . "💳 To'lov: " . h($payment);
                tg_send_message($ADMIN_CHAT_ID, $msg);
            }

            // Mijozga tasdiqlash xabari
            tg_send_message(
                $session['chat_id'],
                "✅ Buyurtmangiz qabul qilindi: <b>{$orderNo}</b>\nJami: <b>"
                . number_format($totalSum, 0, '.', ' ')
                . " so'm</b>\nTez orada operatorimiz siz bilan bog'lanadi."
            );

            send_json_response(['ok' => true, 'order' => $order]);
            break;

        case 'orders':
            $session = require_app_session();
            $orders = read_json('orders', []);
            if (!empty($session['is_admin'])) {
                $result = $orders;
            } else {
                $uid = (string)$session['chat_id'];
                $result = array_values(array_filter($orders, static function ($o) use ($uid) {
                    return (string)($o['telegramId'] ?? '') === $uid;
                }));
            }
            send_json_response(['ok' => true, 'orders' => $result]);
            break;

        case 'admin_update_order':
            require_admin_session();
            $orderNo = trim((string)($body['orderNumber'] ?? ''));
            $newStatus = trim((string)($body['status'] ?? ''));
            if ($orderNo === '' || $newStatus === '') {
                send_json_response(['ok' => false, 'error' => 'Buyurtma raqami va status kerak'], 400);
            }
            $orders = read_json('orders', []);
            $targetBuyer = null;
            foreach ($orders as $idx => $o) {
                if (($o['orderNumber'] ?? '') === $orderNo) {
                    $orders[$idx]['status'] = $newStatus;
                    $targetBuyer = $o['telegramId'] ?? null;
                    break;
                }
            }
            write_json('orders', $orders);
            if ($targetBuyer) {
                tg_send_message(
                    $targetBuyer,
                    "📦 Buyurtmangiz (<b>" . h($orderNo) . "</b>) holati yangilandi:\n<b>" . h($newStatus) . "</b>"
                );
            }
            send_json_response(['ok' => true]);
            break;

        case 'admin_stats':
            require_admin_session();
            $stats = compute_bot_statistics();
            $stats['products_count'] = count(ensure_initial_products());
            $stats['orders_count'] = count(read_json('orders', []));
            send_json_response(['ok' => true, 'stats' => $stats]);
            break;

        default:
            send_json_response(['ok' => false, 'error' => 'Noma’lum action'], 404);
    }
}

// ======================================================
// TELEGRAM WEBHOOK UPDATE QABUL QILUVCHI QISMI
// ======================================================
$rawUpdate = file_get_contents('php://input');
$update = json_decode((string)$rawUpdate, true);

if (!is_array($update)) {
    // Brauzerda ochilganda oddiy holat ko'rsatish
    header('Content-Type: text/plain; charset=utf-8');
    echo "AgroVetBozor Bot ishlamoqda (PHP " . PHP_VERSION . ").";
    exit;
}

// 1) Foydalanuvchi botni bloklagan yoki qayta yoqqanini kuzatish
if (isset($update['my_chat_member'])) {
    $member = $update['my_chat_member'];
    $chatId = (string)($member['chat']['id'] ?? '');
    $newStatus = (string)($member['new_chat_member']['status'] ?? '');
    if ($chatId !== '') {
        if (in_array($newStatus, ['kicked', 'left'], true)) {
            mark_user_left($chatId);
        } elseif ($newStatus === 'member' && isset($member['from'])) {
            record_user_visit($member['from']);
        }
    }
    exit;
}

// 2) Inline tugma bosilishi (Callback Query)
if (isset($update['callback_query'])) {
    $cb = $update['callback_query'];
    $cbId = $cb['id'];
    $from = $cb['from'] ?? [];
    $chatId = (string)($cb['message']['chat']['id'] ?? $from['id'] ?? '');
    $data = (string)($cb['data'] ?? '');

    tg_request('answerCallbackQuery', ['callback_query_id' => $cbId]);

    if ($data === 'new_code') {
        $user = record_user_visit((array)$from);
        if (!empty($user['chat_id'])) {
            $code = issue_verification_code($user);
            send_code_message($chatId, (string)($user['first_name'] ?? 'Mijoz'), $code);
        }
        exit;
    }

    if (is_admin_chat($chatId)) {
        $adminState = read_json('admin_state', []);
        if ($data === 'admin_stats') {
            send_admin_stats($chatId);
        } elseif ($data === 'admin_broadcast') {
            $adminState[$chatId] = 'awaiting_broadcast';
            write_json('admin_state', $adminState);
            tg_send_message(
                $chatId,
                "📢 <b>Reklama xabarini yuboring:</b>\nMatn yoki rasm (izohi bilan) yuboring. Bekor qilish uchun /cancel yozing."
            );
        } elseif ($data === 'admin_refresh') {
            send_admin_menu($chatId);
        }
    }
    exit;
}

// 3) Oddiy xabarlar (/start, /admin, reklama kontenti)
if (isset($update['message'])) {
    $msg = $update['message'];
    $from = $msg['from'] ?? [];
    $chatId = (string)($msg['chat']['id'] ?? '');
    $text = trim((string)($msg['text'] ?? ''));

    if ($chatId === '') {
        exit;
    }

    $user = record_user_visit($from);

    // Admin reklama yuborish rejimida bo'lsa:
    if (is_admin_chat($chatId)) {
        $adminState = read_json('admin_state', []);
        if (($adminState[$chatId] ?? '') === 'awaiting_broadcast') {
            if ($text === '/cancel' || $text === '/start' || $text === '/admin') {
                unset($adminState[$chatId]);
                write_json('admin_state', $adminState);
            } else {
                unset($adminState[$chatId]);
                write_json('admin_state', $adminState);
                run_broadcast_from_message($chatId, $msg);
                exit;
            }
        }
    }

    if (strpos($text, '/start') === 0) {
        $code = issue_verification_code($user);
        send_code_message($chatId, $user['first_name'] ?? 'Mijoz', $code);

        if (is_admin_chat($chatId)) {
            tg_send_message($chatId, "👑 Siz Direktor (Admin) sifatida aniqlandingiz. Admin panel uchun /admin buyrug'ini bosing.");
        }
        exit;
    }

    if ($text === '/admin' && is_admin_chat($chatId)) {
        send_admin_menu($chatId);
        exit;
    }

    // Boshqa oddiy xabarlarga yo'naltirish
    tg_send_message(
        $chatId,
        "🌱 <b>AgroVetBozor</b> ilovasiga kirish uchun /start buyrug'ini bosing va 6 xonali kodingizni oling."
    );
}

// ======================================================
// XABAR YUBORUVCHI YORDAMCHILAR
// ======================================================
function send_code_message(string $chatId, string $firstName, string $code): void
{
    $html = "Assalomu alaykum, <b>" . h($firstName) . "</b>! 👋\n\n"
        . "🌱 <b>AgroVetBozor</b> ilovasiga kirish uchun 6 xonali tasdiqlash kodingiz:\n\n"
        . "🔐 <code>{$code}</code>\n\n"
        . "Pastdagi <b>Copy</b> tugmasini bosing va ilovaga kirib kodni joylashtiring (kod 10 daqiqa amal qiladi).";

    $keyboard = [
        'inline_keyboard' => [
            [
                [
                    'text'      => '📋 Copy',
                    'copy_text' => ['text' => $code],
                ],
                [
                    'text'          => '🔄 Yangi kod',
                    'callback_data' => 'new_code',
                ],
            ],
        ],
    ];

    $res = tg_send_message($chatId, $html, $keyboard);
    // Agar eski Telegram serveri copy_text ni qabul qilmasa, oddiy tugmasiz qayta yuborish
    if (empty($res['ok'])) {
        tg_send_message($chatId, $html, [
            'inline_keyboard' => [
                [['text' => '🔄 Yangi kod olish', 'callback_data' => 'new_code']],
            ],
        ]);
    }
}

function send_admin_menu(string $chatId): void
{
    $stats = compute_bot_statistics();
    $text = "👑 <b>AgroVetBozor — Direktor Admin Paneli</b>\n\n"
        . "👥 Jami a'zolar: <b>{$stats['total_users']}</b> (Faol: <b>{$stats['active_users']}</b>)\n"
        . "📅 Bugun kirganlar: <b>{$stats['daily_entered']}</b> | Chiqib ketgan: <b>{$stats['daily_left']}</b>\n\n"
        . "Kerakli bo'limni tanlang:";

    tg_send_message($chatId, $text, [
        'inline_keyboard' => [
            [
                ['text' => '📊 Batafsil statistika', 'callback_data' => 'admin_stats'],
            ],
            [
                ['text' => '📢 Reklama xabar yuborish', 'callback_data' => 'admin_broadcast'],
            ],
            [
                ['text' => '🔄 Yangilash', 'callback_data' => 'admin_refresh'],
            ],
        ],
    ]);
}

function send_admin_stats(string $chatId): void
{
    $s = compute_bot_statistics();
    $productsCount = count(ensure_initial_products());
    $ordersCount = count(read_json('orders', []));

    $text = "📊 <b>AgroVetBozor — To'liq Statistika</b>\n\n"
        . "📆 <b>Kunlik (Bugun):</b>\n"
        . "   • Kirganlar: <b>{$s['daily_entered']}</b>\n"
        . "   • Chiqib ketgan / bloklagan: <b>{$s['daily_left']}</b>\n\n"
        . "🗓 <b>Haftalik (7 kun):</b>\n"
        . "   • Kirganlar: <b>{$s['weekly_entered']}</b>\n"
        . "   • Chiqib ketgan / bloklagan: <b>{$s['weekly_left']}</b>\n\n"
        . "📅 <b>Oylik (30 kun):</b>\n"
        . "   • Kirganlar: <b>{$s['monthly_entered']}</b>\n"
        . "   • Chiqib ketgan / bloklagan: <b>{$s['monthly_left']}</b>\n\n"
        . "👥 <b>Umumiy holat:</b>\n"
        . "   • Jami foydalanuvchilar: <b>{$s['total_users']}</b>\n"
        . "   • Faol foydalanuvchilar: <b>{$s['active_users']}</b>\n"
        . "   • Chiqib ketganlar: <b>{$s['left_users']}</b>\n\n"
        . "🛒 Mahsulotlar: <b>{$productsCount}</b> | Buyurtmalar: <b>{$ordersCount}</b>";

    tg_send_message($chatId, $text, [
        'inline_keyboard' => [
            [['text' => '📢 Reklama yuborish', 'callback_data' => 'admin_broadcast']],
            [['text' => '⬅️ Admin menyu', 'callback_data' => 'admin_refresh']],
        ],
    ]);
}

function run_broadcast_from_message(string $adminChatId, array $msg): void
{
    $users = read_json('users', []);
    $sent = 0;
    $failed = 0;

    $hasPhoto = isset($msg['photo']) && is_array($msg['photo']) && count($msg['photo']) > 0;
    $lastPhoto = $hasPhoto ? end($msg['photo']) : null;
    $photoFileId = is_array($lastPhoto) ? ($lastPhoto['file_id'] ?? null) : null;
    $caption = (string)($msg['caption'] ?? '');
    $text = (string)($msg['text'] ?? '');

    tg_send_message($adminChatId, "⏳ Reklama tarqatilmoqda...");

    foreach ($users as $uid => $u) {
        if (($u['status'] ?? 'active') !== 'active') {
            continue;
        }
        if ($hasPhoto && $photoFileId) {
            $res = tg_request('sendPhoto', [
                'chat_id' => $uid,
                'photo'   => $photoFileId,
                'caption' => $caption,
            ]);
        } else {
            $res = tg_request('sendMessage', [
                'chat_id'                  => $uid,
                'text'                     => $text,
                'disable_web_page_preview' => false,
            ]);
        }

        if (!empty($res['ok'])) {
            $sent++;
        } else {
            $failed++;
            $errCode = (int)($res['error_code'] ?? 0);
            if ($errCode === 403) {
                mark_user_left((string)$uid);
            }
        }
        usleep(40000); // Telegram flood limitdan saqlanish
    }

    tg_send_message(
        $adminChatId,
        "✅ <b>Reklama tarqatish yakunlandi!</b>\n\n"
        . "📨 Yetkazildi: <b>{$sent}</b> kishiga\n"
        . "❌ Yetib bormadi / chiqib ketgan: <b>{$failed}</b>"
    );
}
