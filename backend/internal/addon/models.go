package addon

import (
	"fmt"
	"net"
	"net/url"
	"strings"
)

// AddonManifest describes an external scraper addon service (/manifest.json).
type AddonManifest struct {
	ID           string   `json:"id"`
	Name         string   `json:"name"`
	Version      string   `json:"version"`
	Description  string   `json:"description"`
	Capabilities []string `json:"capabilities"`
	SourceCount  int      `json:"sourceCount"`
}

// NormalizeAddonURL cleans a pasted domain or URL into an addon base URL without trailing /manifest.json or /.
func NormalizeAddonURL(raw string, allowLocal bool) (string, error) {
	u := strings.TrimSpace(raw)
	if u == "" {
		return "", fmt.Errorf("addon url is required")
	}
	if !strings.HasPrefix(u, "http://") && !strings.HasPrefix(u, "https://") {
		if allowLocal && (strings.HasPrefix(u, "localhost") || strings.HasPrefix(u, "127.0.0.1") || strings.Contains(u, ":")) {
			u = "http://" + u
		} else {
			u = "https://" + u
		}
	}
	parsed, err := url.Parse(u)
	if err != nil {
		return "", fmt.Errorf("invalid url: %w", err)
	}
	if parsed.Scheme != "http" && parsed.Scheme != "https" {
		return "", fmt.Errorf("only http and https urls are supported")
	}
	parsed.Path = strings.TrimSuffix(parsed.Path, "/manifest.json")
	parsed.Path = strings.TrimRight(parsed.Path, "/")
	parsed.RawQuery = ""
	parsed.Fragment = ""

	norm := parsed.String()
	if err := ValidateAddonURL(norm, allowLocal); err != nil {
		return "", err
	}
	return norm, nil
}

// ValidateAddonURL enforces SSRF protections against private/loopback networks unless allowLocal=true.
func ValidateAddonURL(rawURL string, allowLocal bool) error {
	parsed, err := url.Parse(rawURL)
	if err != nil {
		return fmt.Errorf("invalid url: %w", err)
	}
	if parsed.Scheme != "http" && parsed.Scheme != "https" {
		return fmt.Errorf("unsupported url scheme %q", parsed.Scheme)
	}
	host := strings.ToLower(parsed.Hostname())
	if host == "" {
		return fmt.Errorf("url missing hostname")
	}
	if allowLocal {
		return nil
	}
	if host == "localhost" || strings.HasSuffix(host, ".local") || strings.HasSuffix(host, ".internal") {
		return fmt.Errorf("local host %q is blocked", host)
	}
	if ip := net.ParseIP(host); ip != nil {
		if isBlockedIP(ip) {
			return fmt.Errorf("private ip %q is blocked", host)
		}
		return nil
	}
	ips, err := net.LookupIP(host)
	if err == nil {
		for _, ip := range ips {
			if isBlockedIP(ip) {
				return fmt.Errorf("host %q resolves to blocked ip %s", host, ip.String())
			}
		}
	}
	return nil
}

func isBlockedIP(ip net.IP) bool {
	return ip.IsLoopback() ||
		ip.IsPrivate() ||
		ip.IsLinkLocalUnicast() ||
		ip.IsLinkLocalMulticast() ||
		ip.IsMulticast() ||
		ip.IsUnspecified()
}
