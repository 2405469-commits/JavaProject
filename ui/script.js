/**
 * Quiz Portal - Client-Side Application Scripts
 * Modern Dev-Focused UI
 */

console.log("🚀 Quiz Portal v2.0 loaded");

// ━━━━━━━━━━━━━━━━━━━ Global Utilities ━━━━━━━━━━━━━━━━━━━

/**
 * Show a toast notification
 */
function showToast(message, type = 'info', duration = 3000) {
  const toast = document.getElementById('toast');
  if (!toast) return;

  toast.textContent = message;
  toast.className = `toast alert alert-${type}`;
  toast.classList.remove('hidden');

  setTimeout(() => {
    toast.classList.add('hidden');
  }, duration);
}

/**
 * Format date to readable string
 */
function formatDate(dateStr) {
  const date = new Date(dateStr);
  return date.toLocaleDateString('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric'
  });
}

/**
 * Format time remaining
 */
function formatTime(seconds) {
  const minutes = Math.floor(seconds / 60);
  const secs = seconds % 60;
  return `${minutes}:${secs < 10 ? '0' : ''}${secs}`;
}

/**
 * Debounce function for expensive operations
 */
function debounce(func, wait) {
  let timeout;
  return function executedFunction(...args) {
    const later = () => {
      clearTimeout(timeout);
      func(...args);
    };
    clearTimeout(timeout);
    timeout = setTimeout(later, wait);
  };
}

/**
 * API request helper with error handling
 */
async function apiCall(endpoint, options = {}) {
  try {
    const response = await fetch(endpoint, {
      headers: {
        'Content-Type': 'application/json',
        ...options.headers
      },
      ...options
    });

    if (!response.ok) {
      throw new Error(`API Error: ${response.status}`);
    }

    return await response.json();
  } catch (error) {
    console.error('API Error:', error);
    throw error;
  }
}

// ━━━━━━━━━━━━━━━━━━━ Layout Management ━━━━━━━━━━━━━━━━━━━

const layout = {
  /**
   * Logout current user
   */
  logout: function() {
    if (confirm('Are you sure you want to sign out?')) {
      localStorage.clear();
      window.location.href = '/';
    }
  },

  /**
   * Navigate to admin panel
   */
  goToAdmin: function() {
    window.location.href = '/admin';
  },

  /**
   * Navigate to quiz
   */
  goToQuiz: function() {
    window.location.href = '/quiz';
  },

  /**
   * Navigate to login
   */
  goToLogin: function() {
    window.location.href = '/';
  }
};

// ━━━━━━━━━━━━━━━━━━━ Performance Monitoring ━━━━━━━━━━━━━━━━━━━

if (window.performance) {
  window.addEventListener('load', () => {
    const perfData = window.performance.timing;
    const pageLoadTime = perfData.loadEventEnd - perfData.navigationStart;
    console.log(`📊 Page load time: ${pageLoadTime}ms`);
  });
}

// ━━━━━━━━━━━━━━━━━━━ Theme Management ━━━━━━━━━━━━━━━━━━━

const theme = {
  isDark: () => window.matchMedia('(prefers-color-scheme: dark)').matches,

  init: function() {
    if (this.isDark()) {
      document.documentElement.style.colorScheme = 'dark';
    }
  }
};

theme.init();

// ━━━━━━━━━━━━━━━━━━━ Keyboard Shortcuts ━━━━━━━━━━━━━━━━━━━

document.addEventListener('keydown', (e) => {
  // Ctrl/Cmd + Enter to submit forms
  if ((e.ctrlKey || e.metaKey) && e.key === 'Enter') {
    const form = e.target.closest('form');
    if (form) {
      form.submit();
    }
  }

  // ESC to close overlays
  if (e.key === 'Escape') {
    const overlays = document.querySelectorAll('.overlay:not(.hidden)');
    if (overlays.length > 0) {
      overlays[overlays.length - 1].classList.add('hidden');
    }
  }
});

// ━━━━━━━━━━━━━━━━━━━ Lazy Loading Images ━━━━━━━━━━━━━━━━━━━

if ('IntersectionObserver' in window) {
  const imageObserver = new IntersectionObserver((entries, observer) => {
    entries.forEach(entry => {
      if (entry.isIntersecting) {
        const img = entry.target;
        if (img.dataset.src) {
          img.src = img.dataset.src;
          img.removeAttribute('data-src');
          observer.unobserve(img);
        }
      }
    });
  });

  document.querySelectorAll('img[data-src]').forEach(img => imageObserver.observe(img));
}

// ━━━━━━━━━━━━━━━━━━━ Data Validation ━━━━━━━━━━━━━━━━━━━

const validate = {
  /**
   * Check if email is valid
   */
  email: (email) => {
    const re = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    return re.test(email);
  },

  /**
   * Check if password is strong enough
   */
  password: (password) => {
    return password.length >= 6;
  },

  /**
   * Check if username is valid
   */
  username: (username) => {
    return username.length >= 3 && username.length <= 20;
  }
};

// ━━━━━━━━━━━━━━━━━━━ Storage Helpers ━━━━━━━━━━━━━━━━━━━

const storage = {
  /**
   * Save draft to localStorage
   */
  saveDraft: (key, data) => {
    localStorage.setItem(`quiz_draft_${key}`, JSON.stringify(data));
  },

  /**
   * Load draft from localStorage
   */
  loadDraft: (key) => {
    const data = localStorage.getItem(`quiz_draft_${key}`);
    return data ? JSON.parse(data) : null;
  },

  /**
   * Clear draft
   */
  clearDraft: (key) => {
    localStorage.removeItem(`quiz_draft_${key}`);
  }
};

// ━━━━━━━━━━━━━━━━━━━ Analytics Tracking ━━━━━━━━━━━━━━━━━━━

const analytics = {
  /**
   * Track custom event
   */
  track: (eventName, eventData = {}) => {
    console.log(`📈 Event: ${eventName}`, eventData);
    
    // Send to server if needed
    if (navigator.sendBeacon) {
      navigator.sendBeacon('/api/analytics', JSON.stringify({
        event: eventName,
        data: eventData,
        timestamp: new Date().toISOString()
      }));
    }
  },

  /**
   * Track page view
   */
  pageView: (page) => {
    analytics.track('page_view', { page });
  }
};

// Track initial page view
analytics.pageView(window.location.pathname);

// ━━━━━━━━━━━━━━━━━━━ Init ━━━━━━━━━━━━━━━━━━━

document.addEventListener('DOMContentLoaded', () => {
  console.log('✅ Quiz Portal Ready');
});