<?php
/**
 * Plugin Name:       ASC Intro — animacja powitalna
 * Plugin URI:        https://strzelnicadomaniow.pl
 * Description:       Odtwarza animację powitalną Advanced Shooting Center przy wejściu na stronę. Domyślnie raz na wizytę, z przyciskiem „Pomiń”.
 * Version:           1.0.0
 * Requires at least: 5.5
 * Requires PHP:      7.0
 * Author:            Advanced Shooting Center
 * License:           GPL-2.0-or-later
 * License URI:       https://www.gnu.org/licenses/gpl-2.0.html
 * Text Domain:       asc-intro
 */

if ( ! defined( 'ABSPATH' ) ) {
	exit; // Bezpośrednie wywołanie pliku — nie robimy nic.
}

define( 'ASC_INTRO_VERSION', '1.0.0' );

/**
 * Czy na tym żądaniu w ogóle wpinać animację?
 *
 * Domyślnie tylko strona główna — animacja wita gościa przy wejściu na serwis,
 * a nie przy każdym przejściu na podstronę czy trafieniu na 404.
 *
 * Filtry do zmiany zachowania (np. w functions.php motywu potomnego):
 *
 *   // na całym serwisie (poprzednie zachowanie)
 *   add_filter( 'asc_intro_should_load', '__return_true' );
 *
 *   // strona główna oraz landing Wrocław
 *   add_filter( 'asc_intro_should_load', function ( $load ) {
 *       return $load || 0 === strpos( $_SERVER['REQUEST_URI'], '/strzelnica-wroclaw' );
 *   } );
 *
 *   // nie pokazuj zalogowanym redaktorom
 *   add_filter( 'asc_intro_should_load', function ( $load ) { return $load && ! is_user_logged_in(); } );
 *
 * @return bool
 */
function asc_intro_should_load() {
	if ( is_admin() || is_feed() || is_embed() ) {
		return false;
	}
	if ( function_exists( 'is_customize_preview' ) && is_customize_preview() ) {
		return false;
	}
	if ( defined( 'REST_REQUEST' ) && REST_REQUEST ) {
		return false;
	}
	if ( defined( 'DOING_AJAX' ) && DOING_AJAX ) {
		return false;
	}

	// Tylko wejście na stronę główną. is_front_page() działa zarówno dla
	// statycznej strony startowej, jak i dla listy wpisów na starcie.
	return (bool) apply_filters( 'asc_intro_should_load', is_front_page() );
}

/**
 * Wersja pliku na potrzeby cache — znacznik czasu modyfikacji, jeśli dostępny.
 *
 * @param string $path Ścieżka pliku.
 * @return string
 */
function asc_intro_asset_version( $path ) {
	$mtime = @filemtime( $path );

	return $mtime ? (string) $mtime : ASC_INTRO_VERSION;
}

/**
 * Wpięcie stylów i skryptu w sekcji <head>.
 */
function asc_intro_enqueue_assets() {
	if ( ! asc_intro_should_load() ) {
		return;
	}

	$dir = plugin_dir_path( __FILE__ );
	$url = plugin_dir_url( __FILE__ );

	wp_enqueue_style(
		'asc-intro',
		$url . 'asc-intro.css',
		array(),
		asc_intro_asset_version( $dir . 'asc-intro.css' )
	);

	// Ostatni argument false => skrypt trafia do <head>, zanim strona się wyrysuje.
	wp_register_script(
		'asc-intro',
		$url . 'asc-intro.js',
		array(),
		asc_intro_asset_version( $dir . 'asc-intro.js' ),
		false
	);

	/**
	 * Konfiguracja animacji. Pełna lista opcji jest w nagłówku pliku asc-intro.js.
	 *
	 *   add_filter( 'asc_intro_config', function ( $config ) {
	 *       $config['frequency'] = 'daily'; // raz na dobę zamiast raz na wizytę
	 *       $config['paths']     = array( '/' ); // tylko strona główna
	 *       return $config;
	 *   } );
	 */
	$config = apply_filters(
		'asc_intro_config',
		array(
			'basePath'  => $url . 'assets/',
			'frequency' => 'session',
		)
	);

	wp_add_inline_script(
		'asc-intro',
		'window.ASC_INTRO_CONFIG = ' . wp_json_encode( $config ) . ';',
		'before'
	);

	wp_enqueue_script( 'asc-intro' );
}
add_action( 'wp_enqueue_scripts', 'asc_intro_enqueue_assets', 5 );

/**
 * Zapasowe wpięcie dla szablonów, które nie wywołują wp_head().
 *
 * Motyw strzelnicadomaniow.pl ma ręcznie pisane szablony (front-page.php,
 * landingi), które budują <head> od zera i nie wołają wp_head(). Kolejka
 * wp_enqueue_script() nigdy się tam nie drukuje, więc animacja by nie ruszyła
 * akurat na stronie głównej. Buforujemy wyjście i — tylko jeśli znaczników
 * jeszcze nie ma — dokładamy je tuż przed </head>.
 *
 * Gdy szablon wywołuje wp_head() normalnie, funkcja niczego nie zmienia.
 */
function asc_intro_buffer_start() {
	if ( ! asc_intro_should_load() ) {
		return;
	}

	ob_start( 'asc_intro_inject_fallback' );
}
add_action( 'template_redirect', 'asc_intro_buffer_start', 1 );

/**
 * Wstawia <link> i <script> przed </head>, jeśli wp_head() ich nie wydrukowało.
 *
 * @param string $html Cała odpowiedź HTML.
 * @return string
 */
function asc_intro_inject_fallback( $html ) {
	// Nie ruszamy odpowiedzi, które nie są stroną HTML.
	if ( ! is_string( $html ) || '' === $html ) {
		return $html;
	}

	$head_end = stripos( $html, '</head>' );
	if ( false === $head_end ) {
		return $html;
	}

	// wp_head() zadziałało — nie dublujemy.
	if ( false !== strpos( $html, 'asc-intro.js' ) ) {
		return $html;
	}

	$dir = plugin_dir_path( __FILE__ );
	$url = plugin_dir_url( __FILE__ );

	$config = apply_filters(
		'asc_intro_config',
		array(
			'basePath'  => $url . 'assets/',
			'frequency' => 'session',
		)
	);

	$css = esc_url( $url . 'asc-intro.css?ver=' . asc_intro_asset_version( $dir . 'asc-intro.css' ) );
	$js  = esc_url( $url . 'asc-intro.js?ver=' . asc_intro_asset_version( $dir . 'asc-intro.js' ) );

	// Te same atrybuty co w asc_intro_keep_script_blocking() — skrypt musi
	// wykonać się w <head>, zanim strona się wyrysuje.
	$tags = sprintf(
		"\n<link rel=\"stylesheet\" id=\"asc-intro-css\" href=\"%s\" media=\"all\">\n"
			. "<script id=\"asc-intro-js-before\">window.ASC_INTRO_CONFIG = %s;</script>\n"
			. "<script id=\"asc-intro-js\" data-no-optimize=\"1\" data-no-defer=\"1\""
			. " data-no-minify=\"1\" data-cfasync=\"false\" src=\"%s\"></script>\n",
		$css,
		wp_json_encode( $config ),
		$js
	);

	return substr( $html, 0, $head_end ) . $tags . substr( $html, $head_end );
}

/**
 * Wtyczki optymalizujące (WP Rocket, LiteSpeed, Autoptimize, SG Optimizer,
 * Cloudflare Rocket Loader) domyślnie odraczają wszystkie skrypty. Ten musi
 * wykonać się w <head>, zanim strona się wyrysuje — inaczej treść serwisu
 * mignie na ułamek sekundy przed animacją. Poniższe atrybuty to standardowe
 * oznaczenia „nie ruszaj tego skryptu", rozpoznawane przez te wtyczki.
 *
 * @param string $tag    Znacznik <script>.
 * @param string $handle Uchwyt skryptu.
 * @return string
 */
function asc_intro_keep_script_blocking( $tag, $handle ) {
	if ( 'asc-intro' !== $handle ) {
		return $tag;
	}

	$attributes = ' data-no-optimize="1" data-no-defer="1" data-no-minify="1" data-cfasync="false" ';

	return str_replace( ' src=', $attributes . 'src=', $tag );
}
add_filter( 'script_loader_tag', 'asc_intro_keep_script_blocking', 10, 2 );

/**
 * Podpowiedź dla przeglądarki, żeby wcześniej nawiązała połączenie po plik wideo.
 *
 * @param array  $hints Lista adresów.
 * @param string $relation_type Typ podpowiedzi.
 * @return array
 */
function asc_intro_resource_hints( $hints, $relation_type ) {
	if ( 'preconnect' !== $relation_type || ! asc_intro_should_load() ) {
		return $hints;
	}

	$host = wp_parse_url( plugin_dir_url( __FILE__ ), PHP_URL_HOST );
	$site = wp_parse_url( home_url(), PHP_URL_HOST );

	if ( $host && $site && $host !== $site ) {
		$hints[] = '//' . $host;
	}

	return $hints;
}
add_filter( 'wp_resource_hints', 'asc_intro_resource_hints', 10, 2 );
