const root = document.documentElement;
root.dataset.theme = localStorage.getItem('theme') ?? '';

addEventListener('DOMContentLoaded', () => {
	const toggle = document.querySelector('[data-toggle-theme]');
	toggle?.removeAttribute('hidden');
	toggle?.addEventListener('click', () => {
		const dark = getComputedStyle(root).colorScheme === 'dark'
			|| (root.dataset.theme === '' && matchMedia('(prefers-color-scheme: dark)').matches);
		root.dataset.theme = dark ? 'light' : 'dark';
		localStorage.setItem('theme', root.dataset.theme);
	});
});
