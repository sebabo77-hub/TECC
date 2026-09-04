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
 * Filtry do zmiany zachowania (np. w functions.php motywu potomnego):
 *
 *   // tylko strona główna
 *   add_filter( 'asc_intro_should_load', function ( $load ) { return is_front_page(); } );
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

	return (bool) apply_filters( 'asc_intro_should_load', true );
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
