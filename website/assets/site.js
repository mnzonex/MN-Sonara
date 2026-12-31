(function(){
  "use strict";
  document.documentElement.classList.add("js");

  // Reveal the app-preview screenshots only after their images are ready.
  var showcaseImages=document.querySelectorAll(".showcase-media img");
  showcaseImages.forEach(function(img){
    function revealImage(){
      window.requestAnimationFrame(function(){
        img.classList.add("is-loaded");
      });
    }
    if(img.complete&&img.naturalWidth>0){
      revealImage();
    }else{
      img.addEventListener("load",revealImage,{once:true});
      img.addEventListener("error",revealImage,{once:true});
    }
  });
  var menuButton=document.getElementById("menu-toggle");
  var menu=document.getElementById("nav-links");
  if(menuButton&&menu){
    menuButton.addEventListener("click",function(){
      var open=menuButton.getAttribute("aria-expanded")==="true";
      menuButton.setAttribute("aria-expanded",String(!open));
      menuButton.setAttribute("aria-label",open?"Open navigation menu":"Close navigation menu");
      menu.classList.toggle("is-open",!open);
    });
    menu.querySelectorAll("a").forEach(function(link){
      link.addEventListener("click",function(){
        menu.classList.remove("is-open");
        menuButton.setAttribute("aria-expanded","false");
        menuButton.setAttribute("aria-label","Open navigation menu");
      });
    });
    document.addEventListener("click",function(event){
      if(!menu.contains(event.target)&&!menuButton.contains(event.target)){
        menu.classList.remove("is-open");
        menuButton.setAttribute("aria-expanded","false");
        menuButton.setAttribute("aria-label","Open navigation menu");
      }
    });
  }

  var sectionNavLinks = menu ? Array.prototype.slice.call(menu.querySelectorAll("[data-nav-section]")) : [];
  if (sectionNavLinks.length) {
    function setActiveSection(sectionName) {
      sectionNavLinks.forEach(function (link) {
        if (link.getAttribute("data-nav-section") === sectionName) {
          link.setAttribute("aria-current", "page");
        } else {
          link.removeAttribute("aria-current");
        }
      });
    }

    function updateActiveSection() {
      var header = document.querySelector(".site-header");
      var marker = (header ? header.getBoundingClientRect().height : 68) + 36;
      var featureSection = document.getElementById("features");
      var downloadSection = document.getElementById("downloads");
      var platformsSection = document.getElementById("platforms");
      var activeSection = "home";

      if (featureSection && featureSection.getBoundingClientRect().top <= marker) {
        activeSection = "features";
      }
      if (downloadSection && downloadSection.getBoundingClientRect().top <= marker) {
        activeSection = "downloads";
      }
      if (platformsSection) {
        var platformsRect = platformsSection.getBoundingClientRect();
        if (platformsRect.top <= marker && platformsRect.bottom > marker) {
          activeSection = "platforms";
        }
      }
      setActiveSection(activeSection);
    }

    var activeSectionFrame = 0;
    function scheduleActiveSectionUpdate() {
      if (activeSectionFrame) return;
      activeSectionFrame = window.requestAnimationFrame(function () {
        activeSectionFrame = 0;
        updateActiveSection();
      });
    }

    window.addEventListener("scroll", scheduleActiveSectionUpdate, { passive: true });
    window.addEventListener("resize", scheduleActiveSectionUpdate);
    window.addEventListener("hashchange", scheduleActiveSectionUpdate);
    window.addEventListener("load", scheduleActiveSectionUpdate);
    scheduleActiveSectionUpdate();
  }

  var revealNodes=document.querySelectorAll(".reveal-item,.content-panel,.about-card,.donate-box");
  if("IntersectionObserver" in window&&!window.matchMedia("(prefers-reduced-motion: reduce)").matches){
    revealNodes.forEach(function(node){node.classList.add("reveal-item");});
    var observer=new IntersectionObserver(function(entries){
      entries.forEach(function(entry){
        if(entry.isIntersecting){
          entry.target.classList.add("is-visible");
          observer.unobserve(entry.target);
        }
      });
    },{threshold:.12});
    revealNodes.forEach(function(node){observer.observe(node);});
  }else{
    revealNodes.forEach(function(node){node.classList.add("is-visible");});
  }

  var copyButton=document.getElementById("copy-payid");
  var copyStatus=document.getElementById("copy-status");
  if(copyButton){
    copyButton.addEventListener("click",function(){
      var value=copyButton.getAttribute("data-copy")||"";
      var copyPromise=navigator.clipboard&&navigator.clipboard.writeText
        ?navigator.clipboard.writeText(value)
        :Promise.reject(new Error("Clipboard unavailable"));
      copyPromise.then(function(){
        copyButton.textContent="Copied";
        if(copyStatus)copyStatus.textContent="Binance Pay ID copied.";
      }).catch(function(){
        var field=document.getElementById("payid-value");
        if(field){
          var range=document.createRange();
          range.selectNodeContents(field);
          var selection=window.getSelection();
          if(selection){selection.removeAllRanges();selection.addRange(range);}
        }
        if(copyStatus)copyStatus.textContent="Select and copy the Pay ID above.";
      });
    });
  }

  /* MN Sonara blocker detection: cosmetic bait + same-origin resource probe. */
  (function initSonaraBlockerNotice() {
    var bypassKey = "mnSonaraBlockerNoticeBypass";
    var probes = [];
    var overlay = null;
    var detectionPromise = null;
    var lastDetectionAt = 0;
    var lastDetectionValue = false;

    function isBypassed() {
      try { return window.sessionStorage.getItem(bypassKey) === "1"; }
      catch (error) { return false; }
    }
    function setBypassed(value) {
      try {
        if (value) window.sessionStorage.setItem(bypassKey, "1");
        else window.sessionStorage.removeItem(bypassKey);
      } catch (error) {}
    }

    function addProbes() {
      if (!document.body || probes.length) return;
      var definitions = [
        { cls: "adsbox" }, { cls: "ad-placement" }, { cls: "ad-banner" },
        { cls: "ad-container" }, { cls: "ad-wrapper" }, { cls: "ad-slot" },
        { cls: "ad-unit" }, { cls: "adsbygoogle" }, { cls: "advertisement" },
        { cls: "banner-ad" }, { cls: "sponsored-content" },
        { id: "ad-banner" }, { id: "google_ads_iframe" },
        { id: "google_ads_frame" }, { id: "ad-container" }
      ];
      definitions.forEach(function (definition) {
        var element = document.createElement("div");
        if (definition.cls) element.className = definition.cls;
        if (definition.id) element.id = definition.id;
        element.setAttribute("aria-hidden", "true");
        element.textContent = "Advertisement";
        element.style.cssText =
          "position:absolute!important;left:-10000px!important;top:0!important;" +
          "width:24px!important;min-width:24px!important;height:24px!important;" +
          "min-height:24px!important;display:block!important;visibility:visible!important;" +
          "opacity:1!important;overflow:hidden!important;pointer-events:none!important;";
        document.body.appendChild(element);
        probes.push(element);
      });
    }

    function hasBlockedProbe() {
      return probes.some(function (element) {
        if (!document.documentElement.contains(element)) return true;
        var style = window.getComputedStyle(element);
        var rect = element.getBoundingClientRect();
        return style.display === "none" || style.visibility === "hidden" ||
          Number(style.opacity) === 0 || element.offsetWidth < 2 ||
          element.offsetHeight < 2 || rect.width < 2 || rect.height < 2 ||
          element.getClientRects().length === 0;
      });
    }

    function detectBlocker(force) {
      if (isBypassed()) return Promise.resolve(false);
      if (detectionPromise) return detectionPromise;
      if (!force && lastDetectionAt && Date.now() - lastDetectionAt < 10000) {
        return Promise.resolve(lastDetectionValue);
      }
      addProbes();
      detectionPromise = new Promise(function (resolve) {
        var script = document.createElement("script");
        var finished = false;
        window.__mnSonaraAdsProbeLoaded = false;
        function finish(blocked) {
          if (finished) return;
          finished = true;
          script.onload = null;
          script.onerror = null;
          if (script.parentNode) script.parentNode.removeChild(script);
          var result = !!blocked || hasBlockedProbe();
          lastDetectionValue = result;
          lastDetectionAt = Date.now();
          resolve(result);
        }
        script.async = true;
        script.src = "/ads.js?probe=" + Date.now();
        script.onload = function () {
          window.setTimeout(function () {
            finish(window.__mnSonaraAdsProbeLoaded !== true);
          }, 500);
        };
        script.onerror = function () { finish(true); };
        document.head.appendChild(script);
        window.setTimeout(function () {
          finish(window.__mnSonaraAdsProbeLoaded !== true);
        }, 1800);
      }).then(function (result) {
        detectionPromise = null;
        return result;
      });
      return detectionPromise;
    }

    function closeNotice() {
      if (overlay) overlay.hidden = true;
    }

    function showNotice() {
      if (!document.body) return;
      if (!overlay) {
        overlay = document.createElement("div");
        overlay.className = "mnsonara-blocker-backdrop";
        overlay.innerHTML =
          '<section class="mnsonara-blocker-dialog" role="dialog" aria-modal="true" aria-labelledby="mnsonara-blocker-title">' +
            '<button class="mnsonara-blocker-close" type="button" aria-label="Close notice">×</button>' +
            '<div class="mnsonara-blocker-icon" aria-hidden="true">🛡️</div>' +
            '<p class="mnsonara-blocker-kicker">BROWSER NOTICE</p>' +
            '<h2 id="mnsonara-blocker-title">An ad blocker may be active</h2>' +
            '<p class="mnsonara-blocker-copy">MN Sonara detected that your browser may be filtering advertising-related page resources. This site does not require ads to download the app, but allowing this website can help its page resources load correctly.</p>' +
            '<div class="mnsonara-blocker-steps" hidden>' +
              '<strong>How to allow MN Sonara</strong>' +
              '<ol><li>Open the Extensions icon beside your browser address bar.</li>' +
              '<li>Find your ad blocker and pause it for <b>mnsonara.vercel.app</b>, or add this site to its allowlist.</li>' +
              '<li>Return here and press <b>Retry</b>.</li></ol>' +
              '<p>On Chrome or Edge, use the Extensions menu. In Firefox, open Extensions and change the blocker’s site permission.</p>' +
            '</div>' +
            '<div class="mnsonara-blocker-actions">' +
              '<button class="mnsonara-blocker-button mnsonara-blocker-help" type="button" aria-expanded="false">How to disable</button>' +
              '<button class="mnsonara-blocker-button mnsonara-blocker-retry" type="button">Retry</button>' +
            '</div>' +
            '<button class="mnsonara-blocker-continue" type="button">Continue to website anyway</button>' +
            '<p class="mnsonara-blocker-footnote">Detection varies by browser and blocker. A privacy filter can sometimes trigger this notice too.</p>' +
          '</section>';
        document.body.appendChild(overlay);
        var closeButton = overlay.querySelector(".mnsonara-blocker-close");
        var helpButton = overlay.querySelector(".mnsonara-blocker-help");
        var steps = overlay.querySelector(".mnsonara-blocker-steps");
        closeButton.addEventListener("click", closeNotice);
        helpButton.addEventListener("click", function () {
          steps.hidden = !steps.hidden;
          helpButton.setAttribute("aria-expanded", String(!steps.hidden));
          helpButton.textContent = steps.hidden ? "How to disable" : "Hide instructions";
        });
        overlay.querySelector(".mnsonara-blocker-retry").addEventListener("click", function () {
          setBypassed(false);
          window.location.reload();
        });
        overlay.querySelector(".mnsonara-blocker-continue").addEventListener("click", function () {
          setBypassed(true);
          closeNotice();
        });
        overlay.addEventListener("click", function (event) {
          if (event.target === overlay) closeNotice();
        });
        document.addEventListener("keydown", function (event) {
          if (event.key === "Escape" && overlay && !overlay.hidden) closeNotice();
        });
      }
      overlay.hidden = false;
    }

    document.addEventListener("click", function (event) {
      var target = event.target;
      if (target && target.nodeType === 3) target = target.parentElement;
      var link = target && target.closest ? target.closest("a[href]") : null;
      if (!link || !/github\.com\/mnzonex\/MN-Sonara\/releases\/latest\/download\//i.test(link.href)) return;
      event.preventDefault();
      event.stopPropagation();
      if (event.stopImmediatePropagation) event.stopImmediatePropagation();
      detectBlocker(true).then(function (blocked) {
        if (blocked) showNotice();
        else window.location.href = link.href;
      });
    }, true);

    window.setTimeout(function () {
      detectBlocker(false).then(function (blocked) {
        if (blocked) showNotice();
      });
    }, 350);
  })();

})();